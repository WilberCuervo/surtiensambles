package com.empresarial.auth.infrastructure.drivenadapters.postgres.entity;

import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;
import lombok.Data;

@Data
@Table("rol_permiso")
public class RolePermissionEntity {
    @Id private Long id;
    private Long rolId;
    private Long permisoId;
}
