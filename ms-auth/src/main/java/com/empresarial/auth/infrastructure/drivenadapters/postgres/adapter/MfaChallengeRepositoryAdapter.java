package com.empresarial.auth.infrastructure.drivenadapters.postgres.adapter;

import java.time.Instant;
import java.util.UUID;
import org.springframework.r2dbc.core.DatabaseClient;
import org.springframework.stereotype.Repository;
import com.empresarial.auth.application.port.out.MfaChallengeRepository;
import reactor.core.publisher.Mono;

@Repository
public class MfaChallengeRepositoryAdapter implements MfaChallengeRepository {
    private final DatabaseClient db;
    public MfaChallengeRepositoryAdapter(DatabaseClient db) { this.db=db; }
    @Override public Mono<Void> create(UUID id, Long userId, String hash, Instant created, Instant expires) {
        return db.sql("INSERT INTO auth_mfa_challenge(id,user_id,otp_hash,created_at,expires_at) VALUES(:i,:u,:h,:c,:e)")
                .bind("i",id).bind("u",userId).bind("h",hash).bind("c",created).bind("e",expires).fetch().rowsUpdated().then();
    }
    @Override public Mono<Long> consumeValid(UUID id, String hash, Instant now, int max) {
        return db.sql("UPDATE auth_mfa_challenge SET consumed_at=:n WHERE id=:i AND otp_hash=:h AND consumed_at IS NULL AND expires_at>:n AND attempts<:m RETURNING user_id")
                .bind("n",now).bind("i",id).bind("h",hash).bind("m",max).map((r,m)->r.get("user_id",Long.class)).one();
    }
    @Override public Mono<Integer> registerFailure(UUID id, Instant now, int max) {
        return db.sql("UPDATE auth_mfa_challenge SET attempts=attempts+1 WHERE id=:i AND consumed_at IS NULL AND expires_at>:n AND attempts<:m")
                .bind("i",id).bind("n",now).bind("m",max).fetch().rowsUpdated().map(Long::intValue);
    }
    @Override public Mono<Boolean> reserveResend(UUID id, String hash, Instant now, Instant expiry, int max) {
        return db.sql("UPDATE auth_mfa_challenge SET resend_count=resend_count+1,otp_hash=:h,expires_at=:e WHERE id=:i AND consumed_at IS NULL AND expires_at>:n AND resend_count<:m RETURNING id")
                .bind("h",hash).bind("e",expiry).bind("i",id).bind("n",now).bind("m",max).map((r,m)->true).one().defaultIfEmpty(false);
    }
    @Override public Mono<Long> findActiveUserId(UUID id, Instant now) {
        return db.sql("SELECT user_id FROM auth_mfa_challenge WHERE id=:i AND consumed_at IS NULL AND expires_at>:n")
                .bind("i",id).bind("n",now).map((r,m)->r.get("user_id",Long.class)).one();
    }
}
