package com.empresarial.auth.domain.model;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

import com.empresarial.auth.domain.valueobject.RefreshTokenStatus;

/** Persisted refresh-token metadata. Only a one-way token hash is retained. */
public record RefreshTokenRecord(String tokenHash, UUID sessionId, UUID familyId,
        RefreshTokenStatus status, Instant createdAt, Instant expiresAt,
        Instant consumedAt, Instant revokedAt, String replacedByHash) {
    public RefreshTokenRecord {
        Objects.requireNonNull(tokenHash, "tokenHash is required");
        if (!tokenHash.matches("[0-9a-f]{64}")) throw new IllegalArgumentException("tokenHash must be a SHA-256 hex digest");
        Objects.requireNonNull(sessionId, "sessionId is required");
        Objects.requireNonNull(familyId, "familyId is required");
        Objects.requireNonNull(status, "status is required");
        Objects.requireNonNull(createdAt, "createdAt is required");
        Objects.requireNonNull(expiresAt, "expiresAt is required");
        if (!expiresAt.isAfter(createdAt)) throw new IllegalArgumentException("token expiry must follow creation");
        if (status == RefreshTokenStatus.CONSUMED && (consumedAt == null || replacedByHash == null || revokedAt != null))
            throw new IllegalArgumentException("consumed token must reference its replacement");
        if (status == RefreshTokenStatus.REVOKED && (revokedAt == null || consumedAt != null || replacedByHash != null))
            throw new IllegalArgumentException("revoked token must have a revocation timestamp");
    }
}
