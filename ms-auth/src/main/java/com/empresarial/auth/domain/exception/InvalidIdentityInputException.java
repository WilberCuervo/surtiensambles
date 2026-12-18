package com.empresarial.auth.domain.exception;

public class InvalidIdentityInputException extends BusinessException {
    private static final long serialVersionUID = 1L;

    public InvalidIdentityInputException() {
        super("INVALID_IDENTITY_INPUT", "Identity data is invalid");
    }
}
