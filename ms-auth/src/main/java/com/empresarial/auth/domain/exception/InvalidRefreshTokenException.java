package com.empresarial.auth.domain.exception;

/** Neutral error for every unusable refresh token. */
public final class InvalidRefreshTokenException extends RuntimeException {
    public InvalidRefreshTokenException() { super("Refresh token is invalid"); }
}
