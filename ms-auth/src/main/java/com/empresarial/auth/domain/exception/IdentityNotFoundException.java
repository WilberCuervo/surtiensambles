package com.empresarial.auth.domain.exception;

public class IdentityNotFoundException extends BusinessException {
    private static final long serialVersionUID = 1L;

    public IdentityNotFoundException() {
        super("IDENTITY_NOT_FOUND", "User was not found");
    }
}
