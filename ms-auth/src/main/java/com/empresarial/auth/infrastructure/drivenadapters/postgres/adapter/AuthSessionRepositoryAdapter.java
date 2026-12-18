package com.empresarial.auth.infrastructure.drivenadapters.postgres.adapter;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.springframework.stereotype.Repository;
import com.empresarial.auth.application.port.out.SessionRepository;
import com.empresarial.auth.domain.model.AuthSession;
import com.empresarial.auth.domain.valueobject.SessionStatus;
import com.empresarial.auth.infrastructure.drivenadapters.postgres.entity.AuthSessionEntity;
import com.empresarial.auth.infrastructure.drivenadapters.postgres.repository.AuthSessionReactiveRepository;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

@Repository
public class AuthSessionRepositoryAdapter implements SessionRepository {
    private final AuthSessionReactiveRepository repository;
    public AuthSessionRepositoryAdapter(AuthSessionReactiveRepository repository) { this.repository = repository; }

    @Override public Mono<AuthSession> save(AuthSession session) { return repository.save(toEntity(session)).map(this::toDomain); }
    @Override public Mono<AuthSession> findById(UUID id) { return repository.findById(id).map(this::toDomain); }
    @Override public Mono<AuthSession> findByIdForUpdate(UUID id) { return repository.findByIdForUpdate(id).map(this::toDomain); }
    @Override public Flux<AuthSession> findByUserId(Long userId) { return repository.findSessionsByUserId(userId).map(this::toDomain); }
    @Override public Mono<Integer> touchActive(UUID id, Instant now) { return repository.touchActive(id, now); }
    @Override public Mono<Integer> revoke(UUID id, Instant now, String reason) { return repository.revoke(id, now, reason); }
    @Override public Mono<Integer> revokeAllByUserId(Long userId, Instant now, String reason) { return repository.revokeAllByUserId(userId, now, reason); }

    private AuthSessionEntity toEntity(AuthSession source) {
        AuthSessionEntity target = new AuthSessionEntity();
        target.setId(source.id()); target.setUserId(source.userId()); target.setStatus(source.status().name());
        target.setCreatedAt(source.createdAt()); target.setExpiresAt(source.expiresAt());
        target.setLastActivityAt(source.lastActivityAt()); target.setRevokedAt(source.revokedAt());
        target.setRevocationReason(source.revocationReason()); return target;
    }
    private AuthSession toDomain(AuthSessionEntity source) {
        return new AuthSession(source.getId(), source.getUserId(), SessionStatus.valueOf(source.getStatus()),
                source.getCreatedAt(), source.getExpiresAt(), source.getLastActivityAt(),
                source.getRevokedAt(), source.getRevocationReason());
    }
}
