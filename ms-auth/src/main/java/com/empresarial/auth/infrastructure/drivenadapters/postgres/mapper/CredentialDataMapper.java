package com.empresarial.auth.infrastructure.drivenadapters.postgres.mapper;

import org.springframework.stereotype.Component;

import com.empresarial.auth.domain.model.Credential;
import com.empresarial.auth.domain.valueobject.CredentialStatus;
import com.empresarial.auth.infrastructure.drivenadapters.postgres.entity.CredentialEntity;

@Component
public class CredentialDataMapper {
    public Credential toDomain(CredentialEntity entity) {
        if (entity == null) {
            return null;
        }
        return Credential.reconstitute(entity.getUserId(), entity.getPasswordHash(),
                CredentialStatus.valueOf(entity.getStatus()), entity.getPasswordChangedAt(),
                entity.getCreatedAt(), entity.getUpdatedAt());
    }

    public CredentialEntity toEntity(Credential credential) {
        if (credential == null) {
            return null;
        }
        CredentialEntity entity = new CredentialEntity();
        entity.setUserId(credential.getUserId());
        entity.setPasswordHash(credential.getPasswordHash());
        entity.setStatus(credential.getStatus().name());
        entity.setPasswordChangedAt(credential.getPasswordChangedAt());
        entity.setCreatedAt(credential.getCreatedAt());
        entity.setUpdatedAt(credential.getUpdatedAt());
        return entity;
    }
}
