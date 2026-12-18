package com.empresarial.auth.infrastructure.helpers.security;

import static org.junit.jupiter.api.Assertions.*;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Base64;
import java.util.Date;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.empresarial.auth.application.model.VerifiedAccessToken;
import io.jsonwebtoken.Jwts;
import reactor.test.StepVerifier;

class JwtServiceTest {
    private static final Instant NOW = Instant.parse("2026-10-16T00:00:00Z");
    private static KeyPair keys;
    private static KeyPair otherKeys;
    private JwtService service;

    @BeforeAll static void generateKeys() throws Exception {
        KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
        generator.initialize(2048);
        keys = generator.generateKeyPair();
        otherKeys = generator.generateKeyPair();
    }
    @BeforeEach void setUp() { service = new JwtService(properties(keys, "issuer", "audience", 240, "RS256"),
            Clock.fixed(NOW, ZoneOffset.UTC), new ObjectMapper()); }

    @Test void issuesAndValidatesRs256TokenWithStableSubjectAndMinimalClaims() {
        var issued = service.issue(42L, List.of("USER_READ", "ROLE_MANAGE", "USER_READ"));
        assertEquals(240, issued.expiresInSeconds());
        assertEquals(NOW.plusSeconds(240), issued.expiresAt());
        StepVerifier.create(service.verify(issued.value()))
                .expectNext(new VerifiedAccessToken("42", List.of("ROLE_MANAGE", "USER_READ")))
                .verifyComplete();

        var claims = Jwts.parser().verifyWith(keys.getPublic()).clock(() -> Date.from(NOW))
                .build().parseSignedClaims(issued.value()).getPayload();
        assertEquals("issuer", claims.getIssuer());
        assertEquals("42", claims.getSubject());
        assertEquals(NOW, claims.getIssuedAt().toInstant());
        assertEquals(NOW.plusSeconds(240), claims.getExpiration().toInstant());
        assertNotNull(claims.getId());
        assertNull(claims.get("password"));
        assertNull(claims.get("passwordHash"));
        assertNull(claims.get("username"));
        assertNull(claims.get("roles"));
    }

    @Test void rejectsMalformedExpiredAndTamperedTokens() {
        expectInvalid("not-a-jwt");
        String valid = service.issue(42L, List.of()).value();
        String tampered = valid.substring(0, valid.length() - 1) + (valid.endsWith("a") ? "b" : "a");
        expectInvalid(tampered);
        expectInvalid(token(keys, "issuer", "audience", NOW.minusSeconds(600), NOW.minusSeconds(300), "RS256", true));
    }

    @Test void rejectsWrongIssuerAudienceAlgorithmAndMissingClaims() {
        expectInvalid(token(keys, "other-issuer", "audience", NOW, NOW.plusSeconds(30), "RS256", true));
        expectInvalid(token(keys, "issuer", "other-audience", NOW, NOW.plusSeconds(30), "RS256", true));
        expectInvalid(token(keys, "issuer", "audience", NOW, NOW.plusSeconds(30), "RS512", true));
        expectInvalid(token(keys, "issuer", "audience", NOW, NOW.plusSeconds(30), "RS256", false));
    }

    @Test void rejectsSignatureFromUntrustedPublicKeyAndInvalidStartupKeyPair() {
        expectInvalid(token(otherKeys, "issuer", "audience", NOW, NOW.plusSeconds(30), "RS256", true));
        assertThrows(IllegalStateException.class, () -> new JwtService(properties(keys, "issuer", "audience", 60, "RS256", otherKeys),
                Clock.fixed(NOW, ZoneOffset.UTC), new ObjectMapper()));
    }

    @Test void rejectsUnsupportedConfiguredAlgorithmAndExcessiveLifetime() {
        assertThrows(IllegalStateException.class, () -> new JwtService(properties(keys, "issuer", "audience", 60, "HS256"),
                Clock.fixed(NOW, ZoneOffset.UTC), new ObjectMapper()));
        assertThrows(IllegalStateException.class, () -> new JwtService(properties(keys, "issuer", "audience", 901, "RS256"),
                Clock.fixed(NOW, ZoneOffset.UTC), new ObjectMapper()));
    }

    private void expectInvalid(String token) {
        StepVerifier.create(service.verify(token)).expectError().verify();
    }
    private static JwtProperties properties(KeyPair pair, String issuer, String audience, long ttl, String algorithm) {
        return properties(pair, issuer, audience, ttl, algorithm, pair);
    }
    private static JwtProperties properties(KeyPair signing, String issuer, String audience, long ttl,
            String algorithm, KeyPair verification) {
        return new JwtProperties(issuer, audience, algorithm, ttl,
                Base64.getEncoder().encodeToString(signing.getPrivate().getEncoded()),
                Base64.getEncoder().encodeToString(verification.getPublic().getEncoded()));
    }
    private static String token(KeyPair pair, String issuer, String audience, Instant issuedAt, Instant expiresAt,
            String algorithm, boolean requiredClaims) {
        var builder = Jwts.builder().issuer(issuer).audience().add(audience).and().subject("42")
                .issuedAt(Date.from(issuedAt)).expiration(Date.from(expiresAt));
        if (requiredClaims) builder.id(UUID.randomUUID().toString()).claim("permissions", List.of("ROLE_READ"));
        return builder.signWith(pair.getPrivate(), "RS256".equals(algorithm) ? Jwts.SIG.RS256 : Jwts.SIG.RS512).compact();
    }
}
