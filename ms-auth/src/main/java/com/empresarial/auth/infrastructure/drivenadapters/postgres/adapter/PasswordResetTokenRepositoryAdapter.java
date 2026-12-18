package com.empresarial.auth.infrastructure.drivenadapters.postgres.adapter;

import java.time.Instant;

import org.springframework.r2dbc.core.DatabaseClient;
import org.springframework.stereotype.Repository;

import com.empresarial.auth.application.port.out.PasswordResetTokenRepository;

import reactor.core.publisher.Mono;

@Repository
public class PasswordResetTokenRepositoryAdapter implements PasswordResetTokenRepository {
    private final DatabaseClient database;

    public PasswordResetTokenRepositoryAdapter(DatabaseClient database) { this.database = database; }

    @Override
    public Mono<Void> save(String hash, Long userId, Instant createdAt, Instant expiresAt) {
        return database.sql("INSERT INTO password_reset_token (token_hash, user_id, created_at, expires_at) VALUES (:hash, :userId, :createdAt, :expiresAt)")
                .bind("hash", hash).bind("userId", userId).bind("createdAt", createdAt)
                .bind("expiresAt", expiresAt).fetch().rowsUpdated().then();
    }

    @Override
    public Mono<Long> consumeValid(String hash, Instant now) {
        return database.sql("""
                WITH eligible_user AS (
                    SELECT token.user_id
                    FROM password_reset_token token
                    JOIN usuario user_record ON user_record.id = token.user_id
                    WHERE token.token_hash = :hash
                      AND token.consumed_at IS NULL
                      AND token.expires_at > :now
                    FOR UPDATE OF user_record
                ), consumed AS (
                    UPDATE password_reset_token token
                    SET consumed_at = :now
                    FROM eligible_user eligible
                    WHERE token.user_id = eligible.user_id
                      AND token.consumed_at IS NULL
                      AND token.expires_at > :now
                    RETURNING token.user_id
                )
                SELECT user_id FROM consumed LIMIT 1
                """)
                .bind("hash", hash).bind("now", now)
                .map((row, metadata) -> row.get("user_id", Long.class)).one();
    }
}
