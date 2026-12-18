package com.empresarial.auth.infrastructure.drivenadapters.postgres.mapper;

import org.springframework.stereotype.Component;
import com.empresarial.auth.domain.model.Permiso;
import com.empresarial.auth.domain.valueobject.AuthorizationCode;
import com.empresarial.auth.infrastructure.drivenadapters.postgres.entity.PermissionEntity;

@Component
public class PermissionMapper {
    public Permiso toDomain(PermissionEntity entity) {
        return entity == null ? null : new Permiso(entity.getId(), AuthorizationCode.of(entity.getCode()),
                entity.getNombre(), entity.getDescripcion(), entity.isActivo(), entity.getCreatedAt(), entity.getUpdatedAt());
    }
    public PermissionEntity toEntity(Permiso permission) {
        if (permission == null) return null;
        PermissionEntity entity = new PermissionEntity();
        entity.setId(permission.id()); entity.setCode(permission.code().value()); entity.setNombre(permission.nombre());
        entity.setDescripcion(permission.descripcion()); entity.setActivo(permission.activo());
        entity.setCreatedAt(permission.createdAt()); entity.setUpdatedAt(permission.updatedAt());
        return entity;
    }
}
