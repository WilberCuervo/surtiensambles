package com.empresarial.auth.infrastructure.drivenadapters.password;

import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;

import org.springframework.stereotype.Component;
import com.empresarial.auth.application.port.out.RefreshTokenCrypto;

/** Generates 256-bit opaque tokens and persists only their SHA-256 digest. */
@Component
public final class SecureRefreshTokenCrypto implements RefreshTokenCrypto {
    private final SecureRandom secureRandom = new SecureRandom();
    @Override public String generate() {
        byte[] entropy = new byte[32];
        secureRandom.nextBytes(entropy);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(entropy);
    }
    @Override public String hash(String token) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(token.getBytes(java.nio.charset.StandardCharsets.UTF_8));
            return java.util.HexFormat.of().formatHex(digest);
        } catch (java.security.NoSuchAlgorithmException impossible) {
            throw new IllegalStateException("SHA-256 is unavailable", impossible);
        }
    }
}
