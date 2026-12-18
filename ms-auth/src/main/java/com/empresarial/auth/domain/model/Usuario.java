package com.empresarial.auth.domain.model;

import java.time.Instant;
import java.util.Objects;

import com.empresarial.auth.domain.valueobject.AccountStatus;
import com.empresarial.auth.domain.valueobject.EmailAddress;
import com.empresarial.auth.domain.valueobject.Username;

/** Immutable identity profile. Credentials are stored in {@link Credential}. */
public final class Usuario {

    private final Long id;
    private final Username username;
    private final EmailAddress email;
    private final AccountStatus status;
    private final Instant emailVerifiedAt;
    private final Instant createdAt;
    private final Instant updatedAt;

    private Usuario(Long id, Username username, EmailAddress email, AccountStatus status,
            Instant emailVerifiedAt, Instant createdAt, Instant updatedAt) {
        this.id = id;
        this.username = Objects.requireNonNull(username, "username is required");
        this.email = Objects.requireNonNull(email, "email is required");
        this.status = Objects.requireNonNull(status, "status is required");
        this.emailVerifiedAt = emailVerifiedAt;
        this.createdAt = Objects.requireNonNull(createdAt, "createdAt is required");
        this.updatedAt = Objects.requireNonNull(updatedAt, "updatedAt is required");
    }

    public static Usuario register(String username, String email, Instant now) {
        return new Usuario(null, Username.of(username), EmailAddress.of(email), AccountStatus.PENDING_VERIFICATION,
                null, now, now);
    }

    public static Usuario reconstitute(Long id, String username, String email, AccountStatus status,
            Instant emailVerifiedAt, Instant createdAt, Instant updatedAt) {
        return new Usuario(Objects.requireNonNull(id, "id is required"), Username.of(username),
                EmailAddress.of(email), status, emailVerifiedAt, createdAt, updatedAt);
    }

    public Usuario withId(Long id) {
        return new Usuario(Objects.requireNonNull(id, "id is required"), username, email, status,
                emailVerifiedAt, createdAt, updatedAt);
    }

    public Usuario updateIdentity(String username, String email, Instant now) {
        return new Usuario(id, Username.of(username), EmailAddress.of(email), status,
                Objects.equals(this.email, EmailAddress.of(email)) ? emailVerifiedAt : null,
                createdAt, now);
    }

    public Usuario markDeleted(Instant now) {
        return new Usuario(id, username, email, AccountStatus.DELETED, emailVerifiedAt, createdAt, now);
    }

    public Usuario verifyEmail(Instant now) {
        AccountStatus verifiedStatus = status == AccountStatus.PENDING_VERIFICATION ? AccountStatus.ACTIVE : status;
        return new Usuario(id, username, email, verifiedStatus, now, createdAt, now);
    }

    public Long getId() { return id; }
    public String getUsername() { return username.value(); }
    public String getEmail() { return email.value(); }
    public AccountStatus getStatus() { return status; }
    public Instant getEmailVerifiedAt() { return emailVerifiedAt; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}
