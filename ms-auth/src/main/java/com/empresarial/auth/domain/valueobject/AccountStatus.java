package com.empresarial.auth.domain.valueobject;

/** Lifecycle state of an identity account. */
public enum AccountStatus {
    /** Account exists but the email verification flow has not yet been completed. */
    PENDING_VERIFICATION,
    /** Account is enabled. Authentication enforcement is handled by the authentication capability. */
    ACTIVE,
    /** Account is administratively inactive. */
    DISABLED,
    /** Account has been logically deleted and its records are retained. */
    DELETED
}
