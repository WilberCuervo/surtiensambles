package com.empresarial.auth.domain.model;

import java.time.Instant;
import java.util.Objects;

import com.empresarial.auth.domain.valueobject.CredentialStatus;

/** Password credential, intentionally separate from the identity profile. */
public final class Credential {
    private final Long userId;
    private final String passwordHash;
    private final CredentialStatus status;
    private final Instant passwordChangedAt;
    private final Instant createdAt;
    private final Instant updatedAt;

    private Credential(Long userId, String passwordHash, CredentialStatus status,
            Instant passwordChangedAt, Instant createdAt, Instant updatedAt) {
        this.userId = Objects.requireNonNull(userId, "userId is required");
        this.passwordHash = Objects.requireNonNull(passwordHash, "passwordHash is required");
        if (passwordHash.isBlank()) {
            throw new IllegalArgumentException("passwordHash is required");
        }
        this.status = Objects.requireNonNull(status, "status is required");
        this.passwordChangedAt = Objects.requireNonNull(passwordChangedAt, "passwordChangedAt is required");
        this.createdAt = Objects.requireNonNull(createdAt, "createdAt is required");
        this.updatedAt = Objects.requireNonNull(updatedAt, "updatedAt is required");
    }

    public static Credential create(Long userId, String passwordHash, Instant now) {
        return new Credential(userId, passwordHash, CredentialStatus.ACTIVE, now, now, now);
    }

    public static Credential reconstitute(Long userId, String passwordHash, CredentialStatus status,
            Instant passwordChangedAt, Instant createdAt, Instant updatedAt) {
        return new Credential(userId, passwordHash, status, passwordChangedAt, createdAt, updatedAt);
    }

    public Long getUserId() { return userId; }
    public String getPasswordHash() { return passwordHash; }
    public CredentialStatus getStatus() { return status; }
    public Instant getPasswordChangedAt() { return passwordChangedAt; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public boolean isActive() { return status == CredentialStatus.ACTIVE; }

    public Credential replacePassword(String newPasswordHash, Instant now) {
        if (status == CredentialStatus.DISABLED) {
            throw new IllegalStateException("Disabled credentials cannot be changed");
        }
        return new Credential(userId, newPasswordHash, CredentialStatus.ACTIVE, now, createdAt, now);
    }
}
