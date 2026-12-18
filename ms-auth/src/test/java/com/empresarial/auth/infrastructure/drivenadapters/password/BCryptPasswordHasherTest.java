package com.empresarial.auth.infrastructure.drivenadapters.password;

import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertFalse;

import org.junit.jupiter.api.Test;

class BCryptPasswordHasherTest {

    private final BCryptPasswordHasher passwordHasher = new BCryptPasswordHasher();

    @Test
    void hashDoesNotExposeRawPassword() {
        String rawPassword = "correct horse battery staple";

        String hash = passwordHasher.hash(rawPassword);

        assertNotEquals(rawPassword, hash);
    }

    @Test
    void matchesCorrectPassword() {
        String rawPassword = "correct horse battery staple";
        String hash = passwordHasher.hash(rawPassword);

        assertTrue(passwordHasher.matches(rawPassword, hash));
    }

    @Test
    void rejectsIncorrectPassword() {
        String hash = passwordHasher.hash("correct horse battery staple");

        assertFalse(passwordHasher.matches("incorrect password", hash));
    }
}
