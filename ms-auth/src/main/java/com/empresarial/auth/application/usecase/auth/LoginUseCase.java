package com.empresarial.auth.application.usecase.auth;

import java.util.List;

import com.empresarial.auth.application.model.AuthenticationResult;
import com.empresarial.auth.application.port.in.AuthenticateUserUseCase;
import com.empresarial.auth.application.port.in.EffectivePermissionsUseCase;
import com.empresarial.auth.application.port.in.SessionUseCase;
import com.empresarial.auth.application.port.out.CredentialRepository;
import com.empresarial.auth.application.port.out.PasswordHasher;
import com.empresarial.auth.application.port.out.UsuarioRepository;
import com.empresarial.auth.domain.exception.InvalidCredentialsException;
import com.empresarial.auth.domain.model.Credential;
import com.empresarial.auth.domain.model.Usuario;
import com.empresarial.auth.domain.valueobject.AccountStatus;
import com.empresarial.auth.domain.valueobject.Username;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

/** Authenticates a user without disclosing which credential or account check failed. */
public final class LoginUseCase implements AuthenticateUserUseCase {
    private final UsuarioRepository users;
    private final CredentialRepository credentials;
    private final PasswordHasher passwordHasher;
    private final EffectivePermissionsUseCase effectivePermissions;
    private final SessionUseCase sessions;
    private final com.empresarial.auth.application.service.MfaService mfa;
    private final boolean mfaRequired;
    private final com.empresarial.auth.application.service.AccountProtectionService protection;

    public LoginUseCase(UsuarioRepository users, CredentialRepository credentials, PasswordHasher passwordHasher,
            EffectivePermissionsUseCase effectivePermissions, SessionUseCase sessions) {
        this(users, credentials, passwordHasher, effectivePermissions, sessions, null, false, null);
    }
    public LoginUseCase(UsuarioRepository users, CredentialRepository credentials, PasswordHasher passwordHasher,
            EffectivePermissionsUseCase effectivePermissions, SessionUseCase sessions,
            com.empresarial.auth.application.service.MfaService mfa, boolean mfaRequired) {
        this(users, credentials, passwordHasher, effectivePermissions, sessions, mfa, mfaRequired, null);
    }
    public LoginUseCase(UsuarioRepository users, CredentialRepository credentials, PasswordHasher passwordHasher,
            EffectivePermissionsUseCase effectivePermissions, SessionUseCase sessions,
            com.empresarial.auth.application.service.MfaService mfa, boolean mfaRequired,
            com.empresarial.auth.application.service.AccountProtectionService protection) {
        this.users = users;
        this.credentials = credentials;
        this.passwordHasher = passwordHasher;
        this.effectivePermissions = effectivePermissions;
        this.sessions = sessions;
        this.mfa=mfa; this.mfaRequired=mfaRequired;
        this.protection=protection;
    }

    @Override
    public Mono<AuthenticationResult> authenticate(String username, String password) {
        return Mono.defer(() -> {
            final String normalizedUsername;
            try {
                normalizedUsername = Username.of(username).value();
            } catch (RuntimeException invalidUsername) {
                return anonymousFailure();
            }

            return users.findByUsername(normalizedUsername)
                    .flatMap(user -> authenticateKnownUser(user, password))
                    .switchIfEmpty(Mono.defer(this::anonymousFailure));
        });
    }

    private Mono<AuthenticationResult> authenticateKnownUser(Usuario user, String password) {
        if (user.getStatus() != AccountStatus.ACTIVE) return Mono.error(new InvalidCredentialsException());
        Mono<Void> allowed = protection == null ? Mono.empty() : protection.ensureAllowed(user.getId());
        return allowed.then(Mono.defer(() -> credentials.findByUserId(user.getId())))
                .switchIfEmpty(Mono.error(new InvalidCredentialsException()))
                .flatMap(credential -> {
                    if (!credential.isActive()) return Mono.error(new InvalidCredentialsException());
                    return verifyPassword(password, credential).flatMap(matches -> {
                        if (!matches) return fail(user.getId());
                        return mfaRequired && mfa != null ? mfa.start(user.getId()).map(AuthenticationResult::challenge)
                                : issueToken(user);
                    });
                });
    }

    private Mono<Boolean> verifyPassword(String password, Credential credential) {
        return Mono.fromCallable(() -> passwordHasher.matches(password, credential.getPasswordHash()))
                .subscribeOn(Schedulers.boundedElastic())
                .onErrorReturn(false);
    }

    private Mono<AuthenticationResult> issueToken(Usuario user) {
        return effectivePermissions.effectivePermissions(user.getId())
                .map(permission -> permission.code().value())
                .distinct()
                .collectList()
                .flatMap((List<String> codes) -> sessions.createForLogin(user.getId(), codes))
                .flatMap(issued -> (protection == null ? Mono.<Void>empty() : protection.succeeded(user.getId()))
                        .thenReturn(new AuthenticationResult(issued.accessToken(), issued.accessExpiresAt(),
                        issued.accessExpiresInSeconds(), issued.refreshToken(), issued.refreshExpiresAt(), issued.sessionId())));
    }
    private Mono<AuthenticationResult> fail(Long userId) {
        return (protection == null ? Mono.<Void>empty() : protection.failed(userId))
                .then(Mono.error(new InvalidCredentialsException()));
    }
    private Mono<AuthenticationResult> anonymousFailure() {
        return (protection == null ? Mono.<Void>empty() : protection.anonymousFailure())
                .then(Mono.error(new InvalidCredentialsException()));
    }
}
