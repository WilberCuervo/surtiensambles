package com.empresarial.auth.application.usecase.password;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;

import com.empresarial.auth.application.port.in.ChangePasswordUseCase;
import com.empresarial.auth.application.port.in.SessionUseCase;
import com.empresarial.auth.application.port.out.CredentialRepository;
import com.empresarial.auth.application.port.out.PasswordHasher;
import com.empresarial.auth.application.port.out.TransactionRunner;
import com.empresarial.auth.application.port.out.UsuarioRepository;
import com.empresarial.auth.domain.model.Credential;
import com.empresarial.auth.domain.valueobject.AccountStatus;
import com.empresarial.auth.domain.valueobject.CredentialStatus;
import reactor.core.publisher.Mono;

/** Password policy: at least 12 characters and at most 72 UTF-8 bytes (BCrypt limit). */
public final class CambiarPasswordUseCase implements ChangePasswordUseCase {
    private final UsuarioRepository users;
    private final CredentialRepository credentials;
    private final PasswordHasher hasher;
    private final SessionUseCase sessions;
    private final TransactionRunner transactions;
    private final Clock clock;

    public CambiarPasswordUseCase(UsuarioRepository users, CredentialRepository credentials,
            PasswordHasher hasher, SessionUseCase sessions, TransactionRunner transactions, Clock clock) {
        this.users = users; this.credentials = credentials; this.hasher = hasher;
        this.sessions = sessions; this.transactions = transactions; this.clock = clock;
    }

    @Override public Mono<Void> change(Long userId, String currentPassword, String newPassword) {
        if (userId == null || currentPassword == null || !validPassword(newPassword)) {
            return Mono.error(new IllegalArgumentException("Password does not meet the required policy"));
        }
        return transactions.inTransaction(Mono.defer(() -> users.findById(userId)
                .filter(user -> user.getStatus() == AccountStatus.ACTIVE)
                .switchIfEmpty(Mono.error(new IllegalArgumentException("Password change is unavailable")))
                .then(credentials.findByUserId(userId)
                        .switchIfEmpty(Mono.error(new IllegalArgumentException("Password change is unavailable"))))
                .flatMap(credential -> changeCredential(credential, currentPassword, newPassword))
                .then(Mono.defer(() -> sessions.revokeAll(userId)))));
    }

    private Mono<Void> changeCredential(Credential credential, String currentPassword, String newPassword) {
        if (credential.getStatus() == CredentialStatus.DISABLED
                || !hasher.matches(currentPassword, credential.getPasswordHash())) {
            return Mono.error(new IllegalArgumentException("Password change is unavailable"));
        }
        if (hasher.matches(newPassword, credential.getPasswordHash())) {
            return Mono.error(new IllegalArgumentException("New password must differ from current password"));
        }
        Instant now = clock.instant();
        return credentials.updatePasswordUnlessDisabled(credential.replacePassword(hasher.hash(newPassword), now))
                .switchIfEmpty(Mono.error(new IllegalArgumentException("Password change is unavailable"))).then();
    }

    static boolean validPassword(String value) {
        return value != null && value.length() >= 12
                && value.getBytes(StandardCharsets.UTF_8).length <= 72;
    }
}
