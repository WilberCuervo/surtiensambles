package com.empresarial.auth.application;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import com.empresarial.auth.application.port.out.*;
import com.empresarial.auth.application.usecase.auth.VerifyEmailUseCase;
import com.empresarial.auth.domain.model.Usuario;
import com.empresarial.auth.domain.valueobject.AccountStatus;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

@ExtendWith(MockitoExtension.class)
class VerifyEmailUseCaseTest {
    private static final Instant NOW=Instant.parse("2026-01-02T03:04:05Z");
    @Mock UsuarioRepository users; @Mock EmailVerificationRepository tokens; @Mock RefreshTokenCrypto crypto;
    @Mock NotificationPort notifications; @Mock AuditPort audit; @Mock TransactionRunner transactions;
    private VerifyEmailUseCase useCase;
    @BeforeEach void setup() {
        useCase=new VerifyEmailUseCase(users,tokens,crypto,notifications,audit,transactions,Clock.fixed(NOW,ZoneOffset.UTC),Duration.ofHours(24));
    }

    @Test void knownAndUnknownRequestBothCompleteWithoutReturningIdentity() {
        when(users.findByEmail("known@example.test")).thenReturn(Mono.just(user(1L,AccountStatus.PENDING_VERIFICATION,null)));
        when(users.findByEmail("unknown@example.test")).thenReturn(Mono.empty());
        when(audit.record("EMAIL_VERIFICATION_REQUESTED",1L)).thenReturn(Mono.empty());
        when(crypto.generate()).thenReturn("raw-verification-token-which-is-long-enough");
        when(crypto.hash("raw-verification-token-which-is-long-enough")).thenReturn("persisted-hash");
        when(tokens.create("persisted-hash",1L,NOW,NOW.plus(Duration.ofHours(24)))).thenReturn(Mono.empty());
        when(notifications.sendEmailVerification("known@example.test","raw-verification-token-which-is-long-enough")).thenReturn(Mono.empty());
        StepVerifier.create(useCase.request("known@example.test")).verifyComplete();
        StepVerifier.create(useCase.request("unknown@example.test")).verifyComplete();
        verify(tokens).create("persisted-hash",1L,NOW,NOW.plus(Duration.ofHours(24)));
        verify(notifications).sendEmailVerification("known@example.test","raw-verification-token-which-is-long-enough");
        verify(users).findByEmail("unknown@example.test");
    }

    @Test void validTokenActivatesPendingUserAndTokenHashIsUsedForConsumption() {
        when(transactions.inTransaction(any())).thenAnswer(i->i.getArgument(0));
        when(audit.record("EMAIL_VERIFICATION_CONFIRMED",9L)).thenReturn(Mono.empty());
        Usuario pending=user(9L,AccountStatus.PENDING_VERIFICATION,null);
        when(crypto.hash("raw-verification-token-which-is-long-enough")).thenReturn("token-digest");
        when(tokens.consumeValid("token-digest",NOW)).thenReturn(Mono.just(9L));
        when(users.findById(9L)).thenReturn(Mono.just(pending));
        when(users.update(any(Usuario.class))).thenAnswer(i->Mono.just(i.getArgument(0)));
        StepVerifier.create(useCase.confirm("raw-verification-token-which-is-long-enough")).expectNext(true).verifyComplete();
        verify(tokens).consumeValid("token-digest",NOW);
        verify(users).update(argThat(u->u.getStatus()==AccountStatus.ACTIVE && u.getEmailVerifiedAt().equals(NOW)));
    }

    @Test void invalidExpiredOrPreviouslyConsumedTokenReturnsFalse() {
        when(transactions.inTransaction(any())).thenAnswer(i->i.getArgument(0));
        when(crypto.hash("a-valid-length-verification-token-value")).thenReturn("digest");
        when(tokens.consumeValid("digest",NOW)).thenReturn(Mono.empty());
        StepVerifier.create(useCase.confirm("a-valid-length-verification-token-value")).expectNext(false).verifyComplete();
        StepVerifier.create(useCase.confirm("short")).expectNext(false).verifyComplete();
        verifyNoInteractions(users);
    }

    @Test void disabledAndDeletedUsersAreNeverReactivated() {
        when(transactions.inTransaction(any())).thenAnswer(i->i.getArgument(0));
        when(audit.record("EMAIL_VERIFICATION_CONFIRMED",4L)).thenReturn(Mono.empty());
        for (AccountStatus status : new AccountStatus[] {AccountStatus.DISABLED,AccountStatus.DELETED}) {
            Usuario current=user(4L,status,null);
            when(tokens.consumeValid(eq("digest-"+status),eq(NOW))).thenReturn(Mono.just(4L));
            when(users.findById(4L)).thenReturn(Mono.just(current));
            when(users.update(any(Usuario.class))).thenAnswer(i->Mono.just(i.getArgument(0)));
            String token="token-value-for-"+status+"-which-is-long-enough";
            when(crypto.hash(token)).thenReturn("digest-"+status);
            StepVerifier.create(useCase.confirm(token)).expectNext(true).verifyComplete();
            verify(users).update(argThat(u->u.getStatus()==status && u.getEmailVerifiedAt().equals(NOW)));
        }
    }

    @Test void failedDeliveryIsAuditedAndDoesNotExposeOrReturnTheToken() {
        when(audit.record("EMAIL_VERIFICATION_DELIVERY_FAILED",1L)).thenReturn(Mono.empty());
        when(users.findByEmail("known@example.test")).thenReturn(Mono.just(user(1L,AccountStatus.PENDING_VERIFICATION,null)));
        when(crypto.generate()).thenReturn("raw-verification-token-which-is-long-enough");
        when(crypto.hash(anyString())).thenReturn("persisted-hash");
        when(tokens.create(anyString(),eq(1L),eq(NOW),any())).thenReturn(Mono.empty());
        when(notifications.sendEmailVerification(anyString(),anyString())).thenReturn(Mono.error(new RuntimeException("provider secret")));
        StepVerifier.create(useCase.request("known@example.test")).verifyComplete();
        verify(audit).record("EMAIL_VERIFICATION_DELIVERY_FAILED",1L);
        verify(audit,never()).record("EMAIL_VERIFICATION_REQUESTED",1L);
    }

    @Test void failedPersistenceNeverAttemptsNotificationOrRecordsSuccess() {
        when(users.findByEmail("known@example.test")).thenReturn(Mono.just(user(1L,AccountStatus.PENDING_VERIFICATION,null)));
        when(crypto.generate()).thenReturn("raw-verification-token-which-is-long-enough");
        when(crypto.hash(anyString())).thenReturn("persisted-hash");
        when(tokens.create(anyString(),eq(1L),eq(NOW),any())).thenReturn(Mono.error(new IllegalStateException("storage unavailable")));
        when(audit.record("EMAIL_VERIFICATION_DELIVERY_FAILED",1L)).thenReturn(Mono.empty());
        StepVerifier.create(useCase.request("known@example.test")).verifyComplete();
        verifyNoInteractions(notifications);
        verify(audit, never()).record("EMAIL_VERIFICATION_REQUESTED",1L);
    }

    private static Usuario user(Long id,AccountStatus status,Instant verified) {
        return Usuario.reconstitute(id,"user","known@example.test",status,verified,NOW,NOW);
    }
}
