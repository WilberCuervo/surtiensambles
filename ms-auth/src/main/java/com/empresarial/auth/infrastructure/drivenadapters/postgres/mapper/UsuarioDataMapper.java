package com.empresarial.auth.infrastructure.drivenadapters.postgres.mapper;

import org.springframework.stereotype.Component;

import com.empresarial.auth.domain.model.Usuario;
import com.empresarial.auth.domain.valueobject.AccountStatus;
import com.empresarial.auth.infrastructure.drivenadapters.postgres.entity.UsuarioEntity;

@Component
public class UsuarioDataMapper {

    public Usuario toDomain(UsuarioEntity entity) {
        if (entity == null) {
            return null;
        }
        return Usuario.reconstitute(entity.getId(), entity.getUsername(), entity.getEmail(),
                AccountStatus.valueOf(entity.getStatus()), entity.getEmailVerifiedAt(),
                entity.getCreatedAt(), entity.getUpdatedAt());
    }

    public UsuarioEntity toEntity(Usuario usuario) {
        if (usuario == null) {
            return null;
        }
        UsuarioEntity entity = new UsuarioEntity();
        entity.setId(usuario.getId());
        entity.setUsername(usuario.getUsername());
        entity.setEmail(usuario.getEmail());
        entity.setStatus(usuario.getStatus().name());
        entity.setEmailVerifiedAt(usuario.getEmailVerifiedAt());
        entity.setCreatedAt(usuario.getCreatedAt());
        entity.setUpdatedAt(usuario.getUpdatedAt());
        return entity;
    }
}
