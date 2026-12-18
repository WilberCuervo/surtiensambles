package com.empresarial.auth.domain.model;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

import com.empresarial.auth.domain.valueobject.SessionStatus;

/** A server-side login session. It never contains access or refresh token material. */
public record AuthSession(UUID id, Long userId, SessionStatus status, Instant createdAt,
        Instant expiresAt, Instant lastActivityAt, Instant revokedAt, String revocationReason) {
    public AuthSession {
        Objects.requireNonNull(id, "id is required");
        if (userId == null || userId < 1) throw new IllegalArgumentException("positive userId is required");
        Objects.requireNonNull(status, "status is required");
        Objects.requireNonNull(createdAt, "createdAt is required");
        Objects.requireNonNull(expiresAt, "expiresAt is required");
        Objects.requireNonNull(lastActivityAt, "lastActivityAt is required");
        if (!expiresAt.isAfter(createdAt)) throw new IllegalArgumentException("session expiry must follow creation");
        if (status == SessionStatus.REVOKED && revokedAt == null) throw new IllegalArgumentException("revokedAt is required for revoked sessions");
    }

    public static AuthSession create(UUID id, Long userId, Instant now, Instant expiresAt) {
        return new AuthSession(id, userId, SessionStatus.ACTIVE, now, expiresAt, now, null, null);
    }
}
