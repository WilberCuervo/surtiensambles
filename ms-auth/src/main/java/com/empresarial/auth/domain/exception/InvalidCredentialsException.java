package com.empresarial.auth.domain.exception;

public final class InvalidCredentialsException extends BusinessException {
    private static final long serialVersionUID = 1L;
    public InvalidCredentialsException() {
        super("INVALID_CREDENTIALS", "Invalid username or password");
    }
}
