package com.empresarial.auth.infrastructure.drivenadapters.postgres.adapter;

import java.time.Instant;
import org.springframework.r2dbc.core.DatabaseClient;
import org.springframework.stereotype.Repository;
import com.empresarial.auth.application.port.out.EmailVerificationRepository;
import reactor.core.publisher.Mono;

@Repository
public class EmailVerificationRepositoryAdapter implements EmailVerificationRepository {
    private final DatabaseClient db;
    public EmailVerificationRepositoryAdapter(DatabaseClient db) { this.db=db; }
    @Override public Mono<Void> create(String hash, Long userId, Instant created, Instant expires) {
        return db.sql("INSERT INTO email_verification_token(token_hash,user_id,created_at,expires_at) VALUES(:h,:u,:c,:e)")
                .bind("h",hash).bind("u",userId).bind("c",created).bind("e",expires).fetch().rowsUpdated().then();
    }
    @Override public Mono<Long> consumeValid(String hash, Instant now) {
        return db.sql("UPDATE email_verification_token SET consumed_at=:n WHERE token_hash=:h AND consumed_at IS NULL AND expires_at>:n RETURNING user_id")
                .bind("n",now).bind("h",hash).map((row,meta)->row.get("user_id",Long.class)).one();
    }
}
