package com.empresarial.auth.application.usecase.password;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;

import com.empresarial.auth.application.port.in.PasswordRecoveryUseCase;
import com.empresarial.auth.application.port.in.SessionUseCase;
import com.empresarial.auth.application.port.out.CredentialRepository;
import com.empresarial.auth.application.port.out.PasswordHasher;
import com.empresarial.auth.application.port.out.PasswordResetNotificationPort;
import com.empresarial.auth.application.port.out.PasswordResetTokenRepository;
import com.empresarial.auth.application.port.out.RefreshTokenCrypto;
import com.empresarial.auth.application.port.out.TransactionRunner;
import com.empresarial.auth.application.port.out.UsuarioRepository;
import com.empresarial.auth.domain.model.Credential;
import com.empresarial.auth.domain.valueobject.AccountStatus;
import com.empresarial.auth.domain.valueobject.CredentialStatus;
import reactor.core.publisher.Mono;

/** One-time recovery workflow. Reset links expire after 30 minutes. */
public final class RecuperarPasswordUseCase implements PasswordRecoveryUseCase {
    private static final Duration TOKEN_TTL = Duration.ofMinutes(30);
    private final UsuarioRepository users;
    private final CredentialRepository credentials;
    private final PasswordResetTokenRepository resetTokens;
    private final RefreshTokenCrypto tokenCrypto;
    private final PasswordResetNotificationPort notifications;
    private final PasswordHasher hasher;
    private final SessionUseCase sessions;
    private final TransactionRunner transactions;
    private final Clock clock;

    public RecuperarPasswordUseCase(UsuarioRepository users, CredentialRepository credentials,
            PasswordResetTokenRepository resetTokens, RefreshTokenCrypto tokenCrypto,
            PasswordResetNotificationPort notifications, PasswordHasher hasher, SessionUseCase sessions,
            TransactionRunner transactions, Clock clock) {
        this.users = users; this.credentials = credentials; this.resetTokens = resetTokens;
        this.tokenCrypto = tokenCrypto; this.notifications = notifications; this.hasher = hasher;
        this.sessions = sessions; this.transactions = transactions; this.clock = clock;
    }

    @Override
    public Mono<Void> requestRecovery(String email) {
        if (email == null || email.isBlank() || email.length() > 254) return Mono.empty();
        return users.findByEmail(email.trim().toLowerCase())
                .filter(user -> user.getStatus() == AccountStatus.ACTIVE && user.getEmailVerifiedAt() != null)
                .flatMap(user -> credentials.findByUserId(user.getId())
                        .filter(credential -> credential.getStatus() != CredentialStatus.DISABLED)
                        .flatMap(credential -> createAndDeliver(user.getId(), user.getEmail())))
                .then();
    }

    private Mono<Void> createAndDeliver(Long userId, String email) {
        String token = tokenCrypto.generate();
        Instant now = clock.instant();
        return transactions.inTransaction(resetTokens.save(tokenCrypto.hash(token), userId, now, now.plus(TOKEN_TTL)))
                .then(Mono.defer(() -> notifications.send(email, token)).onErrorResume(error -> Mono.empty()));
    }

    @Override
    public Mono<Void> completeRecovery(String token, String newPassword) {
        if (token == null || token.isBlank() || token.length() > 512
                || !CambiarPasswordUseCase.validPassword(newPassword)) {
            return Mono.error(new IllegalArgumentException("Password reset is unavailable"));
        }
        String hash = tokenCrypto.hash(token);
        return transactions.inTransaction(Mono.defer(() -> {
            Instant now = clock.instant();
            return resetTokens.consumeValid(hash, now)
                    .switchIfEmpty(Mono.error(new IllegalArgumentException("Password reset is unavailable")))
                    .flatMap(userId -> users.findById(userId)
                            .filter(user -> user.getStatus() == AccountStatus.ACTIVE)
                            .switchIfEmpty(Mono.error(new IllegalArgumentException("Password reset is unavailable")))
                            .then(credentials.findByUserId(userId)
                                    .filter(credential -> credential.getStatus() != CredentialStatus.DISABLED)
                                    .switchIfEmpty(Mono.error(new IllegalArgumentException("Password reset is unavailable")))
                                    .flatMap(credential -> updatePassword(credential, newPassword, now))
                                    .then(Mono.defer(() -> sessions.revokeAll(userId)))));
        }));
    }

    private Mono<Void> updatePassword(Credential credential, String newPassword, Instant now) {
        return credentials.updatePasswordUnlessDisabled(credential.replacePassword(hasher.hash(newPassword), now))
                .switchIfEmpty(Mono.error(new IllegalArgumentException("Password reset is unavailable"))).then();
    }

}
