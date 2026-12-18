package com.empresarial.auth.application.usecase.auth;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;

import com.empresarial.auth.application.port.out.AuditPort;
import com.empresarial.auth.application.port.out.EmailVerificationRepository;
import com.empresarial.auth.application.port.out.NotificationPort;
import com.empresarial.auth.application.port.out.RefreshTokenCrypto;
import com.empresarial.auth.application.port.out.UsuarioRepository;
import com.empresarial.auth.application.port.out.TransactionRunner;
import com.empresarial.auth.domain.model.Usuario;
import reactor.core.publisher.Mono;

/** Independent email verification flow; only token hashes are persisted. */
public final class VerifyEmailUseCase {
    private final UsuarioRepository users;
    private final EmailVerificationRepository tokens;
    private final RefreshTokenCrypto crypto;
    private final NotificationPort notifications;
    private final AuditPort audit;
    private final TransactionRunner transactions;
    private final Clock clock;
    private final Duration ttl;

    public VerifyEmailUseCase(UsuarioRepository users, EmailVerificationRepository tokens, RefreshTokenCrypto crypto,
            NotificationPort notifications, AuditPort audit, TransactionRunner transactions, Clock clock, Duration ttl) {
        this.users=users; this.tokens=tokens; this.crypto=crypto; this.notifications=notifications;
        this.audit=audit; this.transactions=transactions; this.clock=clock; this.ttl=ttl;
    }

    public Mono<Void> request(String email) {
        if (email == null || email.isBlank() || email.length() > 254) return Mono.empty();
        Instant now=clock.instant();
        return users.findByEmail(email.trim().toLowerCase())
                .filter(u -> u.getEmailVerifiedAt() == null)
                .flatMap(user -> {
                    String token=crypto.generate();
                    return tokens.create(crypto.hash(token), user.getId(), now, now.plus(ttl))
                            .then(Mono.defer(() -> notifications.sendEmailVerification(user.getEmail(), token)))
                            .then(Mono.defer(() -> audit.record("EMAIL_VERIFICATION_REQUESTED", user.getId())))
                            .onErrorResume(e -> audit.record("EMAIL_VERIFICATION_DELIVERY_FAILED", user.getId()));
                }).then();
    }

    public Mono<Boolean> confirm(String rawToken) {
        if (rawToken == null || rawToken.length() < 32 || rawToken.length() > 256) return Mono.just(false);
        return transactions.inTransaction(tokens.consumeValid(crypto.hash(rawToken), clock.instant())
                .flatMap(userId -> users.findById(userId)
                        .flatMap(user -> users.update(user.verifyEmail(clock.instant())).map(updated -> true).defaultIfEmpty(false))
                        .defaultIfEmpty(false)
                        .flatMap(ok -> audit.record(ok ? "EMAIL_VERIFICATION_CONFIRMED" : "EMAIL_VERIFICATION_REJECTED", userId).thenReturn(ok)))
                .defaultIfEmpty(false));
    }
}
