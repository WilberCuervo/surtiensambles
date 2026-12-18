package com.empresarial.auth.infrastructure.drivenadapters.postgres;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import java.time.Instant;
import java.util.Arrays;

import org.junit.jupiter.api.Test;

import com.empresarial.auth.domain.model.Credential;
import com.empresarial.auth.domain.model.Usuario;
import com.empresarial.auth.domain.valueobject.AccountStatus;
import com.empresarial.auth.domain.valueobject.CredentialStatus;
import com.empresarial.auth.infrastructure.drivenadapters.postgres.entity.CredentialEntity;
import com.empresarial.auth.infrastructure.drivenadapters.postgres.entity.UsuarioEntity;
import com.empresarial.auth.infrastructure.drivenadapters.postgres.mapper.CredentialDataMapper;
import com.empresarial.auth.infrastructure.drivenadapters.postgres.mapper.UsuarioDataMapper;

class IdentityDataMapperTest {
    private static final Instant NOW = Instant.parse("2026-01-02T03:04:05Z");

    @Test
    void mapsUserWithoutAnyCredentialData() {
        Usuario user = Usuario.register("user", "user@example.com", NOW).withId(1L);
        UsuarioDataMapper mapper = new UsuarioDataMapper();

        UsuarioEntity entity = mapper.toEntity(user);
        Usuario restored = mapper.toDomain(entity);

        assertFalse(Arrays.stream(UsuarioEntity.class.getDeclaredFields())
                .anyMatch(field -> field.getName().toLowerCase().contains("password")
                        || field.getName().toLowerCase().contains("hash")));
        assertEquals(1L, restored.getId());
        assertEquals("user", restored.getUsername());
        assertEquals(AccountStatus.PENDING_VERIFICATION, restored.getStatus());
        assertEquals(NOW, restored.getCreatedAt());
    }

    @Test
    void mapsCredentialSeparatelyWithoutIncludingHashInEntityToString() {
        Credential credential = Credential.create(1L, "hash-only-here", NOW);
        CredentialDataMapper mapper = new CredentialDataMapper();

        CredentialEntity entity = mapper.toEntity(credential);
        Credential restored = mapper.toDomain(entity);

        assertEquals(1L, entity.getUserId());
        assertEquals("hash-only-here", restored.getPasswordHash());
        assertEquals(CredentialStatus.ACTIVE, restored.getStatus());
        assertFalse(entity.toString().contains("hash-only-here"));
    }
}
