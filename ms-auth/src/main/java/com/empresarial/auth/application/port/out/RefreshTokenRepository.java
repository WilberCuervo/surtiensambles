package com.empresarial.auth.application.port.out;

import java.time.Instant;
import java.util.UUID;

import com.empresarial.auth.domain.model.RefreshTokenRecord;
import reactor.core.publisher.Mono;

public interface RefreshTokenRepository {
    Mono<RefreshTokenRecord> save(RefreshTokenRecord token);
    Mono<RefreshTokenRecord> findByHashForUpdate(String tokenHash);
    Mono<Integer> consume(String tokenHash, String replacementHash, Instant now);
    Mono<Integer> revokeBySession(UUID sessionId, Instant now);
    Mono<Integer> revokeByFamily(UUID familyId, Instant now, String reason);
    Mono<Integer> revokeByUserId(Long userId, Instant now);
}
