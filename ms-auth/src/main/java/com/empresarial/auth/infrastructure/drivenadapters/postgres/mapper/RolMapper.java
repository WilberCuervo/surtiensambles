package com.empresarial.auth.infrastructure.drivenadapters.postgres.mapper;

import org.springframework.stereotype.Component;
import com.empresarial.auth.domain.model.Rol;
import com.empresarial.auth.domain.valueobject.AuthorizationCode;
import com.empresarial.auth.infrastructure.drivenadapters.postgres.entity.RolEntity;

@Component
public class RolMapper {
    public Rol toDomain(RolEntity entity) {
        return entity == null ? null : new Rol(entity.getId(), AuthorizationCode.of(entity.getCode()), entity.getNombre(),
                entity.getDescripcion(), entity.isActivo(), entity.getCreatedAt(), entity.getUpdatedAt());
    }
    public RolEntity toEntity(Rol role) {
        if (role == null) return null;
        RolEntity entity = new RolEntity();
        entity.setId(role.id()); entity.setCode(role.code().value()); entity.setNombre(role.nombre());
        entity.setDescripcion(role.descripcion()); entity.setActivo(role.activo());
        entity.setCreatedAt(role.createdAt()); entity.setUpdatedAt(role.updatedAt());
        return entity;
    }
}
