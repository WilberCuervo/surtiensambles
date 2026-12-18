package com.empresarial.auth.domain.exception;

public class AuthorizationException extends BusinessException {
    public AuthorizationException(String code, String message) { super(code, message); }
}
