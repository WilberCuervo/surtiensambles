package com.empresarial.auth.application;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import com.empresarial.auth.application.model.IssuedAccessToken;
import com.empresarial.auth.application.port.in.EffectivePermissionsUseCase;
import com.empresarial.auth.application.port.out.AccessTokenIssuer;
import com.empresarial.auth.application.port.out.CredentialRepository;
import com.empresarial.auth.application.port.out.RefreshTokenCrypto;
import com.empresarial.auth.application.port.out.RefreshTokenRepository;
import com.empresarial.auth.application.port.out.SessionRepository;
import com.empresarial.auth.application.port.out.TransactionRunner;
import com.empresarial.auth.application.port.out.UsuarioRepository;
import com.empresarial.auth.application.service.SessionService;
import com.empresarial.auth.domain.exception.InvalidRefreshTokenException;
import com.empresarial.auth.domain.model.AuthSession;
import com.empresarial.auth.domain.model.Credential;
import com.empresarial.auth.domain.model.RefreshTokenRecord;
import com.empresarial.auth.domain.model.Usuario;
import com.empresarial.auth.domain.valueobject.AccountStatus;
import com.empresarial.auth.domain.valueobject.CredentialStatus;
import com.empresarial.auth.domain.valueobject.RefreshTokenStatus;
import com.empresarial.auth.domain.valueobject.SessionStatus;
import com.empresarial.auth.infrastructure.helpers.security.SessionProperties;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

class SessionServiceTest {
    private static final Instant NOW = Instant.parse("2026-01-01T00:00:00Z");
    private static final String OLD_HASH = "a".repeat(64);
    private static final String NEW_HASH = "b".repeat(64);
    private static final UUID SESSION_ID = UUID.fromString("00000000-0000-0000-0000-000000000007");
    private static final UUID FAMILY_ID = UUID.fromString("00000000-0000-0000-0000-000000000008");
    private final SessionRepository sessions = mock(SessionRepository.class);
    private final RefreshTokenRepository refreshTokens = mock(RefreshTokenRepository.class);
    private final RefreshTokenCrypto crypto = mock(RefreshTokenCrypto.class);
    private final TransactionRunner transactions = mock(TransactionRunner.class);
    private final UsuarioRepository users = mock(UsuarioRepository.class);
    private final CredentialRepository credentials = mock(CredentialRepository.class);
    private final EffectivePermissionsUseCase permissions = mock(EffectivePermissionsUseCase.class);
    private final AccessTokenIssuer accessTokens = mock(AccessTokenIssuer.class);
    private SessionService service;

    @BeforeEach void setUp() {
        when(transactions.inTransaction(any())).thenAnswer(call -> call.getArgument(0));
        service = new SessionService(sessions, refreshTokens, crypto, transactions, users, credentials,
                permissions, accessTokens, Clock.fixed(NOW, ZoneOffset.UTC), 30, 30);
    }

    @Test void loginPersistsOnlyTokenHashAndCreatesBoundedSession() {
        when(crypto.generate()).thenReturn("opaque-refresh-token");
        when(crypto.hash("opaque-refresh-token")).thenReturn(OLD_HASH);
        when(sessions.save(any())).thenAnswer(call -> Mono.just(call.getArgument(0)));
        when(refreshTokens.save(any())).thenAnswer(call -> Mono.just(call.getArgument(0)));
        when(accessTokens.issue(7L, List.of("USER_READ")))
                .thenReturn(new IssuedAccessToken("access", NOW.plusSeconds(300), 300));

        StepVerifier.create(service.createForLogin(7L, List.of("USER_READ")))
                .assertNext(result -> {
                    assertEquals("opaque-refresh-token", result.refreshToken());
                    assertEquals(NOW.plusSeconds(30L * 86_400), result.refreshExpiresAt());
                }).verifyComplete();
        ArgumentCaptor<RefreshTokenRecord> captor = ArgumentCaptor.forClass(RefreshTokenRecord.class);
        verify(refreshTokens).save(captor.capture());
        assertEquals(OLD_HASH, captor.getValue().tokenHash());
        assertNotEquals("opaque-refresh-token", captor.getValue().tokenHash());
        verify(sessions).save(argThat(session -> session.userId().equals(7L)
                && session.status() == SessionStatus.ACTIVE && session.expiresAt().equals(NOW.plusSeconds(30L * 86_400))));
    }

    @Test void rotationConsumesOldTokenAndPersistsReplacement() {
        stubsForRefresh(RefreshTokenStatus.ACTIVE, AccountStatus.ACTIVE, CredentialStatus.ACTIVE);
        when(crypto.generate()).thenReturn("next-secret");
        when(crypto.hash("presented-secret")).thenReturn(OLD_HASH);
        when(crypto.hash("next-secret")).thenReturn(NEW_HASH);
        when(refreshTokens.consume(OLD_HASH, NEW_HASH, NOW)).thenReturn(Mono.just(1));
        when(refreshTokens.save(any())).thenAnswer(call -> Mono.just(call.getArgument(0)));
        when(sessions.touchActive(SESSION_ID, NOW)).thenReturn(Mono.just(1));
        when(accessTokens.issue(7L, List.of())).thenReturn(new IssuedAccessToken("new-access", NOW.plusSeconds(300), 300));

        StepVerifier.create(service.refresh("presented-secret"))
                .assertNext(result -> {
                    assertEquals("new-access", result.accessToken());
                    assertEquals("next-secret", result.refreshToken());
                }).verifyComplete();
        verify(refreshTokens).consume(OLD_HASH, NEW_HASH, NOW);
        verify(refreshTokens).findByHashForUpdate(OLD_HASH);
        verify(sessions).findByIdForUpdate(SESSION_ID);
        verify(refreshTokens).save(argThat(token -> token.tokenHash().equals(NEW_HASH)
                && token.familyId().equals(FAMILY_ID) && token.status() == RefreshTokenStatus.ACTIVE));
    }

    @Test void reuseRevokesFamilyAndSessionBeforeReturningNeutralFailure() {
        when(crypto.hash("stolen-old-token")).thenReturn(OLD_HASH);
        when(refreshTokens.findByHashForUpdate(OLD_HASH)).thenReturn(Mono.just(token(RefreshTokenStatus.CONSUMED)));
        when(refreshTokens.revokeByFamily(FAMILY_ID, NOW, "REFRESH_TOKEN_REUSE")).thenReturn(Mono.just(1));

        StepVerifier.create(service.refresh("stolen-old-token"))
                .expectError(InvalidRefreshTokenException.class).verify();
        verify(refreshTokens).revokeByFamily(FAMILY_ID, NOW, "REFRESH_TOKEN_REUSE");
    }

    @Test void disabledCredentialRevokesSessionAndCannotRenew() {
        stubsForRefresh(RefreshTokenStatus.ACTIVE, AccountStatus.ACTIVE, CredentialStatus.DISABLED);
        when(refreshTokens.revokeByFamily(FAMILY_ID, NOW, "ACCOUNT_INELIGIBLE")).thenReturn(Mono.just(1));
        when(sessions.revoke(SESSION_ID, NOW, "ACCOUNT_INELIGIBLE")).thenReturn(Mono.just(1));

        StepVerifier.create(service.refresh("presented-secret"))
                .expectError(InvalidRefreshTokenException.class).verify();
        verify(refreshTokens, never()).consume(anyString(), anyString(), any());
        verify(accessTokens, never()).issue(anyLong(), anyList());
    }

    @Test void logoutCannotRevokeAnotherUsersSession() {
        when(crypto.hash("foreign-token")).thenReturn(OLD_HASH);
        when(refreshTokens.findByHashForUpdate(OLD_HASH)).thenReturn(Mono.just(token(RefreshTokenStatus.ACTIVE)));
        when(sessions.findById(SESSION_ID)).thenReturn(Mono.just(session(9L)));
        StepVerifier.create(service.logout("foreign-token", 7L)).verifyComplete();
        verify(sessions, never()).revoke(any(), any(), anyString());
        verify(refreshTokens, never()).revokeBySession(any(), any());
    }

    @Test void expiredRefreshTokenIsRejectedBeforeAccountOrPermissionLookup() {
        RefreshTokenRecord expired = new RefreshTokenRecord(OLD_HASH, SESSION_ID, FAMILY_ID,
                RefreshTokenStatus.ACTIVE, NOW.minusSeconds(3600), NOW.minusSeconds(1), null, null, null);
        when(crypto.hash("expired-token")).thenReturn(OLD_HASH);
        when(refreshTokens.findByHashForUpdate(OLD_HASH)).thenReturn(Mono.just(expired));
        StepVerifier.create(service.refresh("expired-token")).expectError(InvalidRefreshTokenException.class).verify();
        verifyNoInteractions(users, credentials, permissions, accessTokens);
    }

    @Test void expiredSessionCannotBeRenewed() {
        when(crypto.hash("presented-secret")).thenReturn(OLD_HASH);
        when(refreshTokens.findByHashForUpdate(OLD_HASH)).thenReturn(Mono.just(token(RefreshTokenStatus.ACTIVE)));
        when(sessions.findByIdForUpdate(SESSION_ID)).thenReturn(Mono.just(new AuthSession(SESSION_ID, 7L,
                SessionStatus.ACTIVE, NOW.minusSeconds(7200), NOW.minusSeconds(1), NOW.minusSeconds(5), null, null)));
        StepVerifier.create(service.refresh("presented-secret")).expectError(InvalidRefreshTokenException.class).verify();
        verifyNoInteractions(users, credentials, permissions, accessTokens);
    }

    @Test void logoutAndGlobalRevocationUpdateRefreshTokensAndSessionsTogether() {
        when(crypto.hash("current-refresh")).thenReturn(OLD_HASH);
        when(refreshTokens.findByHashForUpdate(OLD_HASH)).thenReturn(Mono.just(token(RefreshTokenStatus.ACTIVE)));
        when(sessions.findById(SESSION_ID)).thenReturn(Mono.just(session(7L)));
        when(refreshTokens.revokeBySession(SESSION_ID, NOW)).thenReturn(Mono.just(1));
        when(sessions.revoke(SESSION_ID, NOW, "LOGOUT")).thenReturn(Mono.just(1));
        StepVerifier.create(service.logout("current-refresh", 7L)).verifyComplete();
        verify(refreshTokens).revokeBySession(SESSION_ID, NOW);
        verify(sessions).revoke(SESSION_ID, NOW, "LOGOUT");

        when(refreshTokens.revokeByUserId(7L, NOW)).thenReturn(Mono.just(2));
        when(sessions.revokeAllByUserId(7L, NOW, "USER_REQUEST")).thenReturn(Mono.just(2));
        StepVerifier.create(service.revokeAll(7L)).verifyComplete();
        verify(refreshTokens).revokeByUserId(7L, NOW);
        verify(sessions).revokeAllByUserId(7L, NOW, "USER_REQUEST");
    }

    private void stubsForRefresh(RefreshTokenStatus tokenStatus, AccountStatus accountStatus, CredentialStatus credentialStatus) {
        when(crypto.hash("presented-secret")).thenReturn(OLD_HASH);
        when(refreshTokens.findByHashForUpdate(OLD_HASH)).thenReturn(Mono.just(token(tokenStatus)));
        when(sessions.findByIdForUpdate(SESSION_ID)).thenReturn(Mono.just(session(7L)));
        when(users.findById(7L)).thenReturn(Mono.just(Usuario.reconstitute(7L, "u", "u@example.test", accountStatus, null, NOW, NOW)));
        when(credentials.findByUserId(7L)).thenReturn(Mono.just(Credential.reconstitute(7L, "hash", credentialStatus, NOW, NOW, NOW)));
        when(permissions.effectivePermissions(7L)).thenReturn(Flux.empty());
    }

    private static AuthSession session(Long userId) {
        return new AuthSession(SESSION_ID, userId, SessionStatus.ACTIVE, NOW, NOW.plusSeconds(30L * 86_400), NOW, null, null);
    }
    private static RefreshTokenRecord token(RefreshTokenStatus status) {
        return new RefreshTokenRecord(OLD_HASH, SESSION_ID, FAMILY_ID, status, NOW.minusSeconds(1),
                NOW.plusSeconds(30L * 86_400), status == RefreshTokenStatus.CONSUMED ? NOW : null, null,
                status == RefreshTokenStatus.CONSUMED ? NEW_HASH : null);
    }
}
