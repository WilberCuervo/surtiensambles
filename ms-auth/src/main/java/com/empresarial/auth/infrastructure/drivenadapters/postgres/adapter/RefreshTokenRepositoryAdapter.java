package com.empresarial.auth.infrastructure.drivenadapters.postgres.adapter;

import java.time.Instant;
import java.util.UUID;

import org.springframework.stereotype.Repository;
import org.springframework.data.r2dbc.core.R2dbcEntityTemplate;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import com.empresarial.auth.application.port.out.RefreshTokenRepository;
import com.empresarial.auth.domain.model.RefreshTokenRecord;
import com.empresarial.auth.domain.valueobject.RefreshTokenStatus;
import com.empresarial.auth.infrastructure.drivenadapters.postgres.entity.RefreshTokenEntity;
import com.empresarial.auth.infrastructure.drivenadapters.postgres.repository.AuthSessionReactiveRepository;
import com.empresarial.auth.infrastructure.drivenadapters.postgres.repository.RefreshTokenReactiveRepository;
import reactor.core.publisher.Mono;

@Repository
public class RefreshTokenRepositoryAdapter implements RefreshTokenRepository {
    private static final Logger LOGGER = LoggerFactory.getLogger(RefreshTokenRepositoryAdapter.class);
    private final RefreshTokenReactiveRepository repository;
    private final AuthSessionReactiveRepository sessions;
    private final R2dbcEntityTemplate template;
    public RefreshTokenRepositoryAdapter(RefreshTokenReactiveRepository repository, AuthSessionReactiveRepository sessions,
            R2dbcEntityTemplate template) {
        this.repository = repository; this.sessions = sessions; this.template = template;
    }
    @Override public Mono<RefreshTokenRecord> save(RefreshTokenRecord token) { return template.insert(toEntity(token)).map(this::toDomain); }
    @Override public Mono<RefreshTokenRecord> findByHashForUpdate(String hash) { return repository.findByHashForUpdate(hash).map(this::toDomain); }
    @Override public Mono<Integer> consume(String hash, String replacementHash, Instant now) { return repository.consume(hash, replacementHash, now); }
    @Override public Mono<Integer> revokeBySession(UUID sessionId, Instant now) { return repository.revokeBySession(sessionId, now); }
    @Override public Mono<Integer> revokeByFamily(UUID familyId, Instant now, String reason) {
        if ("REFRESH_TOKEN_REUSE".equals(reason)) {
            LOGGER.warn("Refresh token reuse detected; familyId={}, detectedAt={}", familyId, now);
        }
        return repository.revokeByFamily(familyId, now).flatMap(count -> sessions.revokeFamilySessions(familyId, now, reason).thenReturn(count));
    }
    @Override public Mono<Integer> revokeByUserId(Long userId, Instant now) { return repository.revokeByUserId(userId, now); }

    private RefreshTokenEntity toEntity(RefreshTokenRecord source) {
        RefreshTokenEntity target = new RefreshTokenEntity();
        target.setTokenHash(source.tokenHash()); target.setSessionId(source.sessionId()); target.setFamilyId(source.familyId());
        target.setStatus(source.status().name()); target.setCreatedAt(source.createdAt()); target.setExpiresAt(source.expiresAt());
        target.setConsumedAt(source.consumedAt()); target.setRevokedAt(source.revokedAt());
        target.setReplacedByHash(source.replacedByHash()); return target;
    }
    private RefreshTokenRecord toDomain(RefreshTokenEntity source) {
        return new RefreshTokenRecord(source.getTokenHash(), source.getSessionId(), source.getFamilyId(),
                RefreshTokenStatus.valueOf(source.getStatus()), source.getCreatedAt(), source.getExpiresAt(),
                source.getConsumedAt(), source.getRevokedAt(), source.getReplacedByHash());
    }
}
