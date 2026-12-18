package com.empresarial.auth.domain;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.lang.reflect.Field;
import java.time.Instant;
import java.util.Arrays;

import org.junit.jupiter.api.Test;

import com.empresarial.auth.application.usecase.identity.RegisterUserCommand;
import com.empresarial.auth.domain.model.Credential;
import com.empresarial.auth.domain.model.Usuario;
import com.empresarial.auth.domain.valueobject.AccountStatus;
import com.empresarial.auth.domain.valueobject.CredentialStatus;
import com.empresarial.auth.domain.valueobject.EmailAddress;
import com.empresarial.auth.domain.valueobject.Username;

class IdentityDomainTest {
    private static final Instant NOW = Instant.parse("2026-01-02T03:04:05Z");

    @Test
    void createsUserPendingIndependentEmailVerification() {
        Usuario user = Usuario.register("  Alice.Example ", " USER@Example.COM ", NOW);

        assertEquals("alice.example", user.getUsername());
        assertEquals("user@example.com", user.getEmail());
        assertEquals(AccountStatus.PENDING_VERIFICATION, user.getStatus());
        assertEquals(NOW, user.getCreatedAt());
        assertEquals(NOW, user.getUpdatedAt());
        assertEquals(null, user.getEmailVerifiedAt());
        assertFalse(Arrays.stream(Usuario.class.getDeclaredFields())
                .map(Field::getName)
                .anyMatch(name -> name.toLowerCase().contains("password") || name.toLowerCase().contains("hash")));
    }

    @Test
    void registrationCommandDoesNotExposeRawPasswordInToString() {
        RegisterUserCommand command = new RegisterUserCommand("user", "user@example.com", "sensitive-value");

        assertFalse(command.toString().contains("sensitive-value"));
    }

    @Test
    void rejectsInvalidUsernameAndEmail() {
        assertThrows(IllegalArgumentException.class, () -> Username.of("   "));
        assertThrows(IllegalArgumentException.class, () -> EmailAddress.of("not-an-email"));
    }

    @Test
    void rejectsInvalidUserState() {
        assertThrows(NullPointerException.class,
                () -> Usuario.reconstitute(1L, "user", "user@example.com", null, null, NOW, NOW));
        assertThrows(IllegalArgumentException.class, () -> AccountStatus.valueOf("LOCKED"));
    }

    @Test
    void createsCredentialSeparatelyFromUser() {
        Credential credential = Credential.create(44L, "encoded-hash", NOW);

        assertEquals(44L, credential.getUserId());
        assertEquals("encoded-hash", credential.getPasswordHash());
        assertEquals(CredentialStatus.ACTIVE, credential.getStatus());
        assertEquals(NOW, credential.getPasswordChangedAt());
    }

    @Test
    void rejectsInvalidCredentialStateOrHash() {
        assertThrows(IllegalArgumentException.class, () -> Credential.create(1L, " ", NOW));
        assertThrows(NullPointerException.class, () -> Credential.reconstitute(
                1L, "encoded-hash", null, NOW, NOW, NOW));
    }
}
