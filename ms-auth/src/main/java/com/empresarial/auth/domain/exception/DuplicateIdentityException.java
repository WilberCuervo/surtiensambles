package com.empresarial.auth.domain.exception;

public class DuplicateIdentityException extends BusinessException {
    private static final long serialVersionUID = 1L;

    public DuplicateIdentityException() {
        super("IDENTITY_ALREADY_EXISTS", "Username or email is already registered");
    }
}
