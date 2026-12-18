package com.empresarial.auth.application.port.out;

import java.time.Instant;
import reactor.core.publisher.Mono;

/** Atomic per-account failed-authentication state shared by password and MFA flows. */
public interface AccountProtectionRepository {
    Mono<Boolean> isLocked(Long userId, Instant now);
    Mono<Integer> registerFailure(Long userId, Instant now, int maximum, Instant lockUntil);
    Mono<Void> reset(Long userId);
}
