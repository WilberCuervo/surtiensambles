package com.empresarial.auth.infrastructure.drivenadapters.postgres.entity;

import java.time.Instant;
import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;
import lombok.Data;

@Data
@Table("rol")
public class RolEntity {
    @Id private Long id;
    private String code;
    private String nombre;
    private String descripcion;
    private boolean activo;
    private Instant createdAt;
    private Instant updatedAt;
}
