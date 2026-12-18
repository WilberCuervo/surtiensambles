package com.empresarial.auth.infrastructure.drivenadapters.postgres.repository;

import java.time.Instant;
import java.util.UUID;

import org.springframework.data.r2dbc.repository.Modifying;
import org.springframework.data.r2dbc.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.data.repository.reactive.ReactiveCrudRepository;
import org.springframework.stereotype.Repository;

import com.empresarial.auth.infrastructure.drivenadapters.postgres.entity.RefreshTokenEntity;
import reactor.core.publisher.Mono;

@Repository
public interface RefreshTokenReactiveRepository extends ReactiveCrudRepository<RefreshTokenEntity, String> {
    @Query("SELECT * FROM auth_refresh_token WHERE token_hash = :tokenHash FOR UPDATE")
    Mono<RefreshTokenEntity> findByHashForUpdate(@Param("tokenHash") String tokenHash);

    @Modifying
    @Query("UPDATE auth_refresh_token SET status = 'CONSUMED', consumed_at = :now, replaced_by_hash = :replacementHash WHERE token_hash = :tokenHash AND status = 'ACTIVE' AND expires_at > :now")
    Mono<Integer> consume(@Param("tokenHash") String tokenHash, @Param("replacementHash") String replacementHash, @Param("now") Instant now);

    @Modifying
    @Query("UPDATE auth_refresh_token SET status = 'REVOKED', revoked_at = :now WHERE session_id = :sessionId AND status = 'ACTIVE'")
    Mono<Integer> revokeBySession(@Param("sessionId") UUID sessionId, @Param("now") Instant now);

    @Modifying
    @Query("UPDATE auth_refresh_token SET status = 'REVOKED', revoked_at = :now WHERE family_id = :familyId AND status = 'ACTIVE'")
    Mono<Integer> revokeByFamily(@Param("familyId") UUID familyId, @Param("now") Instant now);

    @Modifying
    @Query("UPDATE auth_refresh_token SET status = 'REVOKED', revoked_at = :now WHERE session_id IN (SELECT id FROM auth_session WHERE user_id = :userId) AND status = 'ACTIVE'")
    Mono<Integer> revokeByUserId(@Param("userId") Long userId, @Param("now") Instant now);
}
