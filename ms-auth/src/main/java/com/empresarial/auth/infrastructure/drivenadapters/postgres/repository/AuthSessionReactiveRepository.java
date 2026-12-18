package com.empresarial.auth.infrastructure.drivenadapters.postgres.repository;

import java.time.Instant;
import java.util.UUID;

import org.springframework.data.r2dbc.repository.Modifying;
import org.springframework.data.r2dbc.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.data.repository.reactive.ReactiveCrudRepository;
import org.springframework.stereotype.Repository;

import com.empresarial.auth.infrastructure.drivenadapters.postgres.entity.AuthSessionEntity;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

@Repository
public interface AuthSessionReactiveRepository extends ReactiveCrudRepository<AuthSessionEntity, UUID> {
    @Query("SELECT * FROM auth_session WHERE user_id = :userId ORDER BY created_at DESC")
    Flux<AuthSessionEntity> findSessionsByUserId(@Param("userId") Long userId);

    @Query("SELECT * FROM auth_session WHERE id = :id FOR UPDATE")
    Mono<AuthSessionEntity> findByIdForUpdate(@Param("id") UUID id);

    @Modifying
    @Query("UPDATE auth_session SET last_activity_at = :now WHERE id = :id AND status = 'ACTIVE' AND expires_at > :now")
    Mono<Integer> touchActive(@Param("id") UUID id, @Param("now") Instant now);

    @Modifying
    @Query("UPDATE auth_session SET status = 'REVOKED', revoked_at = :now, revocation_reason = :reason WHERE id = :id AND status = 'ACTIVE'")
    Mono<Integer> revoke(@Param("id") UUID id, @Param("now") Instant now, @Param("reason") String reason);

    @Modifying
    @Query("UPDATE auth_session SET status = 'REVOKED', revoked_at = :now, revocation_reason = :reason WHERE user_id = :userId AND status = 'ACTIVE'")
    Mono<Integer> revokeAllByUserId(@Param("userId") Long userId, @Param("now") Instant now, @Param("reason") String reason);

    @Modifying
    @Query("UPDATE auth_session SET status = 'REVOKED', revoked_at = :now, revocation_reason = :reason WHERE id IN (SELECT DISTINCT session_id FROM auth_refresh_token WHERE family_id = :familyId) AND status = 'ACTIVE'")
    Mono<Integer> revokeFamilySessions(@Param("familyId") UUID familyId, @Param("now") Instant now, @Param("reason") String reason);
}
