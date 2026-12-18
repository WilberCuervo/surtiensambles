package com.empresarial.auth.infrastructure.drivenadapters.postgres.entity;

import java.time.Instant;
import java.util.UUID;

import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;
import lombok.Getter;
import lombok.Setter;

@Getter @Setter
@Table("auth_session")
public class AuthSessionEntity {
    @Id private UUID id;
    private Long userId;
    private String status;
    private Instant createdAt;
    private Instant expiresAt;
    private Instant lastActivityAt;
    private Instant revokedAt;
    private String revocationReason;
}
