package com.empresarial.auth.infrastructure.drivenadapters.postgres.repository;

import java.time.Instant;

import org.springframework.data.r2dbc.repository.Modifying;
import org.springframework.data.r2dbc.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.data.repository.reactive.ReactiveCrudRepository;
import org.springframework.stereotype.Repository;

import com.empresarial.auth.infrastructure.drivenadapters.postgres.entity.CredentialEntity;

import reactor.core.publisher.Mono;

@Repository
public interface CredentialReactiveRepository extends ReactiveCrudRepository<CredentialEntity, Long> {
    @Modifying
    @Query("""
            INSERT INTO credential (user_id, password_hash, status, password_changed_at, created_at, updated_at)
            VALUES (:userId, :passwordHash, :status, :passwordChangedAt, :createdAt, :updatedAt)
            """)
    Mono<Integer> insert(@Param("userId") Long userId, @Param("passwordHash") String passwordHash,
            @Param("status") String status, @Param("passwordChangedAt") Instant passwordChangedAt,
            @Param("createdAt") Instant createdAt, @Param("updatedAt") Instant updatedAt);

    @Modifying
    @Query("""
            UPDATE credential
            SET password_hash = :passwordHash,
                status = :status,
                password_changed_at = :passwordChangedAt,
                updated_at = :updatedAt
            WHERE user_id = :userId
            """)
    Mono<Integer> updateCredential(@Param("userId") Long userId, @Param("passwordHash") String passwordHash,
            @Param("status") String status, @Param("passwordChangedAt") Instant passwordChangedAt,
            @Param("updatedAt") Instant updatedAt);

    @Modifying
    @Query("UPDATE credential SET password_hash = :passwordHash, status = 'ACTIVE', password_changed_at = :passwordChangedAt, updated_at = :updatedAt WHERE user_id = :userId AND status <> 'DISABLED'")
    Mono<Integer> updatePasswordUnlessDisabled(@Param("userId") Long userId,
            @Param("passwordHash") String passwordHash, @Param("passwordChangedAt") Instant passwordChangedAt,
            @Param("updatedAt") Instant updatedAt);
}
