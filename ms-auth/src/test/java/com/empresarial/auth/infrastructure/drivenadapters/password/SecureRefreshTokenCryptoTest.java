package com.empresarial.auth.infrastructure.drivenadapters.password;

import static org.junit.jupiter.api.Assertions.*;

import java.util.Base64;
import org.junit.jupiter.api.Test;

class SecureRefreshTokenCryptoTest {
    private final SecureRefreshTokenCrypto crypto = new SecureRefreshTokenCrypto();

    @Test void generatesUniqueOpaqueValuesWithAtLeast256BitsAndHashesWithoutReturningTheValue() {
        String first = crypto.generate();
        String second = crypto.generate();
        assertEquals(32, Base64.getUrlDecoder().decode(first).length);
        assertNotEquals(first, second);
        String digest = crypto.hash(first);
        assertEquals(64, digest.length());
        assertTrue(digest.matches("[0-9a-f]{64}"));
        assertNotEquals(first, digest);
    }
}
