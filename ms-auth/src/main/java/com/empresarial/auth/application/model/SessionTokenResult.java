package com.empresarial.auth.application.model;

import java.time.Instant;
import java.util.UUID;

public record SessionTokenResult(String accessToken, Instant accessExpiresAt, long accessExpiresInSeconds,
        String refreshToken, Instant refreshExpiresAt, UUID sessionId) { }
