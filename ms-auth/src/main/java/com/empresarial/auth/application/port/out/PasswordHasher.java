package com.empresarial.auth.application.port.out;

/** Provides password hashing without exposing a concrete algorithm to use cases. */
public interface PasswordHasher {

    String hash(String rawPassword);

    boolean matches(String rawPassword, String passwordHash);
}
