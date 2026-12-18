package com.empresarial.auth.infrastructure.drivenadapters.postgres.entity;

import java.time.Instant;

import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@Table("credential")
public class CredentialEntity {
    @Id
    private Long userId;
    private String passwordHash;
    private String status;
    private Instant passwordChangedAt;
    private Instant createdAt;
    private Instant updatedAt;
}
