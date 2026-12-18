package com.empresarial.auth.application;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.empresarial.auth.application.port.in.SessionUseCase;
import com.empresarial.auth.application.port.out.CredentialRepository;
import com.empresarial.auth.application.port.out.PasswordHasher;
import com.empresarial.auth.application.port.out.PasswordResetNotificationPort;
import com.empresarial.auth.application.port.out.PasswordResetTokenRepository;
import com.empresarial.auth.application.port.out.RefreshTokenCrypto;
import com.empresarial.auth.application.port.out.TransactionRunner;
import com.empresarial.auth.application.port.out.UsuarioRepository;
import com.empresarial.auth.application.usecase.password.CambiarPasswordUseCase;
import com.empresarial.auth.application.usecase.password.RecuperarPasswordUseCase;
import com.empresarial.auth.domain.model.Credential;
import com.empresarial.auth.domain.model.Usuario;
import com.empresarial.auth.domain.valueobject.AccountStatus;
import com.empresarial.auth.domain.valueobject.CredentialStatus;

import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

@ExtendWith(MockitoExtension.class)
class PasswordManagementUseCaseTest {
    private static final Instant NOW = Instant.parse("2026-05-06T10:00:00Z");
    private static final Clock CLOCK = Clock.fixed(NOW, ZoneOffset.UTC);
    @Mock private UsuarioRepository users;
    @Mock private CredentialRepository credentials;
    @Mock private PasswordHasher hasher;
    @Mock private SessionUseCase sessions;
    @Mock private TransactionRunner transactions;
    @Mock private PasswordResetTokenRepository resetTokens;
    @Mock private RefreshTokenCrypto crypto;
    @Mock private PasswordResetNotificationPort notification;

    @BeforeEach void transactionsPassThrough() {
        lenient().when(transactions.inTransaction(any())).thenAnswer(call -> call.getArgument(0));
    }

    @Test void changesPasswordAndRevokesSessionsForAuthenticatedSubject() {
        when(users.findById(7L)).thenReturn(Mono.just(user(7L, AccountStatus.ACTIVE, null)));
        when(credentials.findByUserId(7L)).thenReturn(Mono.just(credential(CredentialStatus.ACTIVE)));
        when(hasher.matches("current-password", "old-hash")).thenReturn(true);
        when(hasher.matches("new-password-123", "old-hash")).thenReturn(false);
        when(hasher.hash("new-password-123")).thenReturn("new-hash");
        when(credentials.updatePasswordUnlessDisabled(any())).thenAnswer(call -> Mono.just(call.getArgument(0)));
        when(sessions.revokeAll(7L)).thenReturn(Mono.empty());

        StepVerifier.create(new CambiarPasswordUseCase(users, credentials, hasher, sessions, transactions, CLOCK)
                        .change(7L, "current-password", "new-password-123"))
                .verifyComplete();
        verify(credentials).updatePasswordUnlessDisabled(org.mockito.ArgumentMatchers.argThat(c ->
                c.getPasswordHash().equals("new-hash") && c.getStatus() == CredentialStatus.ACTIVE
                        && c.getPasswordChangedAt().equals(NOW)));
        verify(sessions).revokeAll(7L);
    }

    @Test void rejectsIncorrectCurrentPasswordAndDoesNotRevokeSessions() {
        when(users.findById(7L)).thenReturn(Mono.just(user(7L, AccountStatus.ACTIVE, null)));
        when(credentials.findByUserId(7L)).thenReturn(Mono.just(credential(CredentialStatus.ACTIVE)));
        when(hasher.matches("wrong-password", "old-hash")).thenReturn(false);
        StepVerifier.create(new CambiarPasswordUseCase(users, credentials, hasher, sessions, transactions, CLOCK)
                        .change(7L, "wrong-password", "new-password-123"))
                .expectError(IllegalArgumentException.class).verify();
        verify(credentials, never()).updatePasswordUnlessDisabled(any());
        verify(sessions, never()).revokeAll(anyLong());
    }

    @Test void rejectsPasswordOutsideDocumentedPolicy() {
        StepVerifier.create(new CambiarPasswordUseCase(users, credentials, hasher, sessions, transactions, CLOCK)
                        .change(7L, "current-password", "short"))
                .expectError(IllegalArgumentException.class).verify();
        verify(users, never()).findById(anyLong());
    }

    @Test void disabledCredentialCannotBeChanged() {
        when(users.findById(7L)).thenReturn(Mono.just(user(7L, AccountStatus.ACTIVE, null)));
        when(credentials.findByUserId(7L)).thenReturn(Mono.just(credential(CredentialStatus.DISABLED)));
        StepVerifier.create(new CambiarPasswordUseCase(users, credentials, hasher, sessions, transactions, CLOCK)
                        .change(7L, "current-password", "new-password-123"))
                .expectError(IllegalArgumentException.class).verify();
        verify(credentials, never()).updatePasswordUnlessDisabled(any());
    }

    @Test void missingCredentialCannotBeChanged() {
        when(users.findById(7L)).thenReturn(Mono.just(user(7L, AccountStatus.ACTIVE, null)));
        when(credentials.findByUserId(7L)).thenReturn(Mono.empty());
        StepVerifier.create(new CambiarPasswordUseCase(users, credentials, hasher, sessions, transactions, CLOCK)
                        .change(7L, "current-password", "new-password-123"))
                .expectError(IllegalArgumentException.class).verify();
        verify(credentials, never()).updatePasswordUnlessDisabled(any());
        verify(sessions, never()).revokeAll(anyLong());
    }

    @Test void unknownRecoveryAddressCompletesWithoutCreatingTokenOrExposingIdentity() {
        when(users.findByEmail("unknown@example.test")).thenReturn(Mono.empty());
        StepVerifier.create(recovery().requestRecovery("unknown@example.test")).verifyComplete();
        verify(resetTokens, never()).save(anyString(), anyLong(), any(), any());
        verify(notification, never()).send(anyString(), anyString());
    }

    @Test void recoveryPersistsOnlyDigestAndSuppressesUnconfiguredDeliveryFailure() {
        when(users.findByEmail("verified@example.test")).thenReturn(Mono.just(user(9L, AccountStatus.ACTIVE, NOW)));
        when(credentials.findByUserId(9L)).thenReturn(Mono.just(credentialFor(9L, CredentialStatus.ACTIVE)));
        when(crypto.generate()).thenReturn("raw-one-time-token");
        when(crypto.hash("raw-one-time-token")).thenReturn("digest");
        when(resetTokens.save("digest", 9L, NOW, NOW.plusSeconds(1800))).thenReturn(Mono.empty());
        when(notification.send("verified@example.test", "raw-one-time-token"))
                .thenReturn(Mono.error(new IllegalStateException("not configured")));
        StepVerifier.create(recovery().requestRecovery("verified@example.test ")).verifyComplete();
        verify(resetTokens).save("digest", 9L, NOW, NOW.plusSeconds(1800));
        verify(notification).send("verified@example.test", "raw-one-time-token");
    }

    @Test void successfulRecoveryConsumesTokenUpdatesPasswordAndRevokesSessions() {
        when(crypto.hash("raw-token")).thenReturn("digest");
        when(resetTokens.consumeValid("digest", NOW)).thenReturn(Mono.just(9L));
        when(users.findById(9L)).thenReturn(Mono.just(user(9L, AccountStatus.ACTIVE, NOW)));
        when(credentials.findByUserId(9L)).thenReturn(Mono.just(credentialFor(9L, CredentialStatus.RESET_REQUIRED)));
        when(hasher.hash("recovered-password-123")).thenReturn("replacement-hash");
        when(credentials.updatePasswordUnlessDisabled(any())).thenAnswer(call -> Mono.just(call.getArgument(0)));
        when(sessions.revokeAll(9L)).thenReturn(Mono.empty());
        StepVerifier.create(recovery().completeRecovery("raw-token", "recovered-password-123")).verifyComplete();
        verify(resetTokens).consumeValid("digest", NOW);
        verify(credentials).updatePasswordUnlessDisabled(org.mockito.ArgumentMatchers.argThat(c ->
                c.getPasswordHash().equals("replacement-hash") && c.getStatus() == CredentialStatus.ACTIVE));
        verify(sessions).revokeAll(9L);
        verify(transactions).inTransaction(any());
    }

    @Test void unknownOrExpiredResetTokenIsRejected() {
        when(crypto.hash("bad-token")).thenReturn("digest");
        when(resetTokens.consumeValid("digest", NOW)).thenReturn(Mono.empty());
        StepVerifier.create(recovery().completeRecovery("bad-token", "recovered-password-123"))
                .expectError(IllegalArgumentException.class).verify();
        verify(credentials, never()).updatePasswordUnlessDisabled(any());
    }

    @Test void consumedResetTokenCannotBeReplayed() {
        when(crypto.hash("replayed-token")).thenReturn("digest");
        when(resetTokens.consumeValid("digest", NOW)).thenReturn(Mono.empty());
        StepVerifier.create(recovery().completeRecovery("replayed-token", "recovered-password-123"))
                .expectError(IllegalArgumentException.class).verify();
        StepVerifier.create(recovery().completeRecovery("replayed-token", "recovered-password-123"))
                .expectError(IllegalArgumentException.class).verify();
        verify(resetTokens, org.mockito.Mockito.times(2)).consumeValid("digest", NOW);
        verify(credentials, never()).updatePasswordUnlessDisabled(any());
    }

    private RecuperarPasswordUseCase recovery() {
        return new RecuperarPasswordUseCase(users, credentials, resetTokens, crypto, notification,
                hasher, sessions, transactions, CLOCK);
    }
    private static Credential credential(CredentialStatus status) { return credentialFor(7L, status); }
    private static Credential credentialFor(Long id, CredentialStatus status) {
        return Credential.reconstitute(id, "old-hash", status, NOW.minusSeconds(10), NOW.minusSeconds(100), NOW.minusSeconds(10));
    }
    private static Usuario user(Long id, AccountStatus status, Instant verifiedAt) {
        return Usuario.reconstitute(id, "sample", "verified@example.test", status, verifiedAt, NOW, NOW);
    }
}
