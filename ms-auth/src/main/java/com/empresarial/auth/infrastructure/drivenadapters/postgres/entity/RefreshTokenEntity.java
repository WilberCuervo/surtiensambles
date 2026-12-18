package com.empresarial.auth.infrastructure.drivenadapters.postgres.entity;

import java.time.Instant;
import java.util.UUID;

import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;
import lombok.Getter;
import lombok.Setter;

@Getter @Setter
@Table("auth_refresh_token")
public class RefreshTokenEntity {
    @Id private String tokenHash;
    private UUID sessionId;
    private UUID familyId;
    private String status;
    private Instant createdAt;
    private Instant expiresAt;
    private Instant consumedAt;
    private Instant revokedAt;
    private String replacedByHash;
}
