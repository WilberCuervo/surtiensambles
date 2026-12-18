package com.empresarial.auth.application.port.out;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import com.empresarial.auth.domain.model.AuthSession;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

public interface SessionRepository {
    Mono<AuthSession> save(AuthSession session);
    Mono<AuthSession> findById(UUID id);
    Mono<AuthSession> findByIdForUpdate(UUID id);
    Flux<AuthSession> findByUserId(Long userId);
    Mono<Integer> touchActive(UUID id, Instant now);
    Mono<Integer> revoke(UUID id, Instant now, String reason);
    Mono<Integer> revokeAllByUserId(Long userId, Instant now, String reason);
}
