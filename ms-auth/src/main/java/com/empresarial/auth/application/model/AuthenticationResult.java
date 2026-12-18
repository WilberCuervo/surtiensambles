package com.empresarial.auth.application.model;

import java.time.Instant;
import java.util.UUID;

public record AuthenticationResult(String accessToken, Instant expiresAt, long expiresInSeconds,
        String refreshToken, Instant refreshExpiresAt, UUID sessionId, UUID challengeId) {
    public AuthenticationResult(String accessToken, Instant expiresAt, long expiresInSeconds,
            String refreshToken, Instant refreshExpiresAt, UUID sessionId) {
        this(accessToken, expiresAt, expiresInSeconds, refreshToken, refreshExpiresAt, sessionId, null);
    }
    public boolean mfaRequired() { return challengeId != null; }
    public static AuthenticationResult challenge(UUID id) { return new AuthenticationResult(null,null,0,null,null,null,id); }
}
