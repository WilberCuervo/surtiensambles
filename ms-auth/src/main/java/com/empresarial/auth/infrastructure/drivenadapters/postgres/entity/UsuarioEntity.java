package com.empresarial.auth.infrastructure.drivenadapters.postgres.entity;

import java.time.Instant;

import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;

import lombok.Data;

@Data
@Table("usuario")
public class UsuarioEntity {
    @Id
    private Long id;
    private String username;
    private String email;
    private String status;
    private Instant emailVerifiedAt;
    private Instant createdAt;
    private Instant updatedAt;
}
