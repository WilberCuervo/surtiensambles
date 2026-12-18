package com.empresarial.auth.domain.valueobject;

/** Lifecycle state of a password credential. */
public enum CredentialStatus {
    /** Password credential may be used by authentication. */
    ACTIVE,
    /** Password must be replaced before authentication is allowed. */
    RESET_REQUIRED,
    /** Credential is disabled. */
    DISABLED
}
