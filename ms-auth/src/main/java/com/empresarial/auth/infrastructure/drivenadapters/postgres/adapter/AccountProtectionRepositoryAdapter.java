package com.empresarial.auth.infrastructure.drivenadapters.postgres.adapter;

import java.time.Instant;
import org.springframework.r2dbc.core.DatabaseClient;
import org.springframework.stereotype.Repository;
import com.empresarial.auth.application.port.out.AccountProtectionRepository;
import reactor.core.publisher.Mono;

@Repository
public class AccountProtectionRepositoryAdapter implements AccountProtectionRepository {
    private final DatabaseClient db;
    public AccountProtectionRepositoryAdapter(DatabaseClient db) { this.db = db; }
    @Override public Mono<Boolean> isLocked(Long id, Instant now) {
        return db.sql("SELECT locked_until > :n AS locked FROM auth_account_protection WHERE user_id=:i")
                .bind("n", now).bind("i", id).map((r,m) -> Boolean.TRUE.equals(r.get("locked", Boolean.class)))
                .one().defaultIfEmpty(false);
    }
    @Override public Mono<Integer> registerFailure(Long id, Instant now, int max, Instant lockUntil) {
        return db.sql("""
                INSERT INTO auth_account_protection(user_id, failed_attempts, locked_until, updated_at)
                VALUES(:i, 1, CASE WHEN :m <= 1 THEN :l ELSE NULL END, :n)
                ON CONFLICT(user_id) DO UPDATE SET
                  failed_attempts = CASE WHEN auth_account_protection.locked_until IS NOT NULL AND auth_account_protection.locked_until <= :n
                                         THEN 1 ELSE auth_account_protection.failed_attempts + 1 END,
                  locked_until = CASE WHEN (CASE WHEN auth_account_protection.locked_until IS NOT NULL AND auth_account_protection.locked_until <= :n
                                                THEN 1 ELSE auth_account_protection.failed_attempts + 1 END) >= :m
                                      THEN :l ELSE NULL END,
                  updated_at=:n
                RETURNING failed_attempts
                """).bind("i",id).bind("m",max).bind("l",lockUntil).bind("n",now)
                .map((r,m) -> r.get("failed_attempts", Integer.class)).one();
    }
    @Override public Mono<Void> reset(Long id) {
        return db.sql("DELETE FROM auth_account_protection WHERE user_id=:i").bind("i",id).fetch().rowsUpdated().then();
    }
}
