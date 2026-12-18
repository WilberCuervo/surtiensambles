package com.empresarial.auth.application;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.junit.jupiter.api.Assertions.assertEquals;

import java.time.Instant;
import java.time.Clock;
import java.time.Duration;
import java.time.ZoneOffset;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import com.empresarial.auth.application.model.IssuedAccessToken;
import com.empresarial.auth.application.model.SessionTokenResult;
import com.empresarial.auth.application.port.in.EffectivePermissionsUseCase;
import com.empresarial.auth.application.port.in.SessionUseCase;
import com.empresarial.auth.application.port.out.CredentialRepository;
import com.empresarial.auth.application.port.out.AccountProtectionRepository;
import com.empresarial.auth.application.port.out.AuditPort;
import com.empresarial.auth.application.port.out.PasswordHasher;
import com.empresarial.auth.application.port.out.UsuarioRepository;
import com.empresarial.auth.application.usecase.auth.LoginUseCase;
import com.empresarial.auth.application.service.AccountProtectionService;
import com.empresarial.auth.domain.exception.InvalidCredentialsException;
import com.empresarial.auth.domain.model.Credential;
import com.empresarial.auth.domain.model.Permiso;
import com.empresarial.auth.domain.model.Usuario;
import com.empresarial.auth.domain.valueobject.AccountStatus;
import com.empresarial.auth.domain.valueobject.CredentialStatus;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

class LoginUseCaseTest {
    private static final Instant NOW = Instant.parse("2026-01-01T00:00:00Z");
    private final UsuarioRepository users = mock(UsuarioRepository.class);
    private final CredentialRepository credentials = mock(CredentialRepository.class);
    private final PasswordHasher hasher = mock(PasswordHasher.class);
    private final EffectivePermissionsUseCase permissions = mock(EffectivePermissionsUseCase.class);
    private final SessionUseCase sessions = mock(SessionUseCase.class);
    private final Usuario activeUser = user(AccountStatus.ACTIVE);
    private final Credential activeCredential = credential(CredentialStatus.ACTIVE);
    private LoginUseCase useCase;

    @BeforeEach void setUp() { useCase = new LoginUseCase(users, credentials, hasher, permissions, sessions); }

    @Test void validCredentialsIssueTokenWithCurrentUniquePermissions() {
        when(users.findByUsername("user")).thenReturn(Mono.just(activeUser));
        when(credentials.findByUserId(8L)).thenReturn(Mono.just(activeCredential));
        when(hasher.matches("password", "stored-hash")).thenReturn(true);
        when(permissions.effectivePermissions(8L)).thenReturn(Flux.just(permission("USER_READ"), permission("ROLE_READ"), permission("USER_READ")));
        when(sessions.createForLogin(8L, List.of("USER_READ", "ROLE_READ")))
                .thenReturn(Mono.just(new SessionTokenResult("signed-token", NOW.plusSeconds(300), 300,
                        "opaque-refresh", NOW.plusSeconds(86_400), java.util.UUID.randomUUID())));

        StepVerifier.create(useCase.authenticate(" USER ", "password"))
                .assertNext(result -> {
                    assertEquals("signed-token", result.accessToken());
                    assertEquals(NOW.plusSeconds(300), result.expiresAt());
                }).verifyComplete();
        verify(hasher).matches("password", "stored-hash");
        verify(sessions).createForLogin(8L, List.of("USER_READ", "ROLE_READ"));
    }

    @Test void missingUsernameUsesGenericFailure() {
        when(users.findByUsername("missing")).thenReturn(Mono.empty());
        expectInvalid(useCase.authenticate("missing", "secret"));
        verifyNoInteractions(credentials, hasher, permissions, sessions);
    }

    @Test void wrongPasswordUsesGenericFailureAndDoesNotQueryPermissions() {
        when(users.findByUsername("user")).thenReturn(Mono.just(activeUser));
        when(credentials.findByUserId(8L)).thenReturn(Mono.just(activeCredential));
        when(hasher.matches("wrong", "stored-hash")).thenReturn(false);
        expectInvalid(useCase.authenticate("user", "wrong"));
        verifyNoInteractions(permissions, sessions);
    }

    @Test void wrongPasswordRegistersAccountFailureAndReturnsGenericError() {
        AccountProtectionRepository state=mock(AccountProtectionRepository.class); AuditPort audit=mock(AuditPort.class);
        when(state.isLocked(8L,NOW)).thenReturn(Mono.just(false));
        when(state.registerFailure(8L,NOW,5,NOW.plusSeconds(900))).thenReturn(Mono.just(1));
        when(audit.record("AUTHENTICATION_FAILED",8L)).thenReturn(Mono.empty());
        useCase=new LoginUseCase(users,credentials,hasher,permissions,sessions,null,false,
                new AccountProtectionService(state,audit,java.time.Clock.fixed(NOW,ZoneOffset.UTC),5,Duration.ofMinutes(15)));
        when(users.findByUsername("user")).thenReturn(Mono.just(activeUser));
        when(credentials.findByUserId(8L)).thenReturn(Mono.just(activeCredential));
        when(hasher.matches("wrong","stored-hash")).thenReturn(false);
        expectInvalid(useCase.authenticate("user","wrong"));
        verify(state).registerFailure(8L,NOW,5,NOW.plusSeconds(900));
    }

    @Test void lockedAccountIsRejectedBeforePasswordHashVerification() {
        AccountProtectionRepository state=mock(AccountProtectionRepository.class); AuditPort audit=mock(AuditPort.class);
        when(state.isLocked(8L,NOW)).thenReturn(Mono.just(true));
        useCase=new LoginUseCase(users,credentials,hasher,permissions,sessions,null,false,
                new AccountProtectionService(state,audit,Clock.fixed(NOW,ZoneOffset.UTC),5,Duration.ofMinutes(15)));
        when(users.findByUsername("user")).thenReturn(Mono.just(activeUser));
        expectInvalid(useCase.authenticate("user","password"));
        verifyNoInteractions(hasher,credentials);
    }

    @Test void missingCredentialUsesGenericFailure() {
        when(users.findByUsername("user")).thenReturn(Mono.just(activeUser));
        when(credentials.findByUserId(8L)).thenReturn(Mono.empty());
        expectInvalid(useCase.authenticate("user", "secret"));
        verifyNoInteractions(hasher, permissions, sessions);
    }

    @Test void inactiveOrDeletedUserCannotReceiveToken() {
        for (AccountStatus status : List.of(AccountStatus.DISABLED, AccountStatus.DELETED, AccountStatus.PENDING_VERIFICATION)) {
            Usuario ineligible = user(status);
            when(users.findByUsername("user")).thenReturn(Mono.just(ineligible));
            when(credentials.findByUserId(8L)).thenReturn(Mono.just(activeCredential));
            when(hasher.matches("password", "stored-hash")).thenReturn(true);
            expectInvalid(useCase.authenticate("user", "password"));
        }
        verifyNoInteractions(permissions, sessions);
    }

    @Test void inactiveCredentialCannotReceiveToken() {
        when(users.findByUsername("user")).thenReturn(Mono.just(activeUser));
        when(credentials.findByUserId(8L)).thenReturn(Mono.just(credential(CredentialStatus.DISABLED)));
        when(hasher.matches("password", "stored-hash")).thenReturn(true);
        expectInvalid(useCase.authenticate("user", "password"));
        verifyNoInteractions(permissions, sessions);
    }

    @Test void hasherFailureFailsAuthenticationWithoutLeakingStorageError() {
        when(users.findByUsername("user")).thenReturn(Mono.just(activeUser));
        when(credentials.findByUserId(8L)).thenReturn(Mono.just(activeCredential));
        when(hasher.matches("password", "stored-hash")).thenThrow(new IllegalArgumentException("bad hash"));
        expectInvalid(useCase.authenticate("user", "password"));
        verifyNoInteractions(permissions, sessions);
    }

    private static void expectInvalid(Mono<?> result) {
        StepVerifier.create(result).expectErrorMatches(InvalidCredentialsException.class::isInstance).verify();
    }
    private static Usuario user(AccountStatus status) {
        return Usuario.reconstitute(8L, "user", "user@example.test", status, null, NOW, NOW);
    }
    private static Credential credential(CredentialStatus status) {
        return Credential.reconstitute(8L, "stored-hash", status, NOW, NOW, NOW);
    }
    private static Permiso permission(String code) { return Permiso.create(code, code, null, NOW).withId(1L); }
}
