package com.empresarial.auth.application.model;

import java.time.Instant;
import java.util.UUID;

public record SessionView(UUID id, Instant createdAt, Instant expiresAt, Instant lastActivityAt,
        Instant revokedAt, String revocationReason, boolean active) { }
