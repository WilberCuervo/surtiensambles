package com.empresarial.auth.infrastructure.entrypoints.reactiveweb.dto;

import java.time.Instant;
import java.util.UUID;

public record AuthResponse(String token, String tokenType, Instant expiresAt, long expiresInSeconds,
        String refreshToken, Instant refreshExpiresAt, UUID sessionId, UUID challengeId, boolean mfaRequired) {
    public AuthResponse(String token, String tokenType, Instant expiresAt, long expiresInSeconds,
            String refreshToken, Instant refreshExpiresAt, UUID sessionId) {
        this(token,tokenType,expiresAt,expiresInSeconds,refreshToken,refreshExpiresAt,sessionId,null,false);
    }
}
