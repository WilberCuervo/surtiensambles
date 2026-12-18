package com.empresarial.auth.application.service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import com.empresarial.auth.application.port.out.AccountProtectionRepository;
import com.empresarial.auth.application.port.out.AuditPort;
import com.empresarial.auth.domain.exception.InvalidCredentialsException;
import reactor.core.publisher.Mono;

/** Coordinates account lockout for password and MFA authentication attempts. */
public final class AccountProtectionService {
    private final AccountProtectionRepository repository;
    private final AuditPort audit;
    private final Clock clock;
    private final int maximum;
    private final Duration lockDuration;
    public AccountProtectionService(AccountProtectionRepository repository, AuditPort audit, Clock clock,
            int maximum, Duration lockDuration) {
        if (maximum < 1 || lockDuration == null || lockDuration.isZero() || lockDuration.isNegative())
            throw new IllegalArgumentException("Invalid account protection limits");
        this.repository=repository; this.audit=audit; this.clock=clock; this.maximum=maximum; this.lockDuration=lockDuration;
    }
    public Mono<Void> ensureAllowed(Long userId) {
        return repository.isLocked(userId, clock.instant()).flatMap(locked -> locked
                ? Mono.error(new InvalidCredentialsException()) : Mono.empty());
    }
    public Mono<Void> failed(Long userId) {
        Instant now=clock.instant();
        return repository.registerFailure(userId,now,maximum,now.plus(lockDuration))
                .flatMap(count -> audit.record(count >= maximum ? "AUTH_ACCOUNT_LOCKED" : "AUTHENTICATION_FAILED",userId));
    }
    public Mono<Void> succeeded(Long userId) { return repository.reset(userId); }
    public Mono<Void> anonymousFailure() { return audit.record("AUTHENTICATION_FAILED", null); }
}
