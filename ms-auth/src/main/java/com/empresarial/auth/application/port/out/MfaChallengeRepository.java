package com.empresarial.auth.application.port.out;

import java.time.Instant;
import java.util.UUID;

import reactor.core.publisher.Mono;

public interface MfaChallengeRepository {
    Mono<Void> create(UUID id, Long userId, String otpHash, Instant createdAt, Instant expiresAt);
    Mono<Long> consumeValid(UUID id, String otpHash, Instant now, int maxAttempts);
    Mono<Integer> registerFailure(UUID id, Instant now, int maxAttempts);
    Mono<Boolean> reserveResend(UUID id, String otpHash, Instant now, Instant newExpiry, int maxResends);
    Mono<Long> findActiveUserId(UUID id, Instant now);
}
