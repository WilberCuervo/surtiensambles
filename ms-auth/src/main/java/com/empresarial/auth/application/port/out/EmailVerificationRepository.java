package com.empresarial.auth.application.port.out;

import java.time.Instant;
import reactor.core.publisher.Mono;

public interface EmailVerificationRepository {
    Mono<Void> create(String tokenHash, Long userId, Instant createdAt, Instant expiresAt);
    Mono<Long> consumeValid(String tokenHash, Instant now);
}
