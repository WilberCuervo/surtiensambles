package com.empresarial.auth.infrastructure.helpers.security;

import java.io.IOException;
import java.security.KeyFactory;
import java.security.PrivateKey;
import java.security.PublicKey;
import java.security.interfaces.RSAKey;
import java.security.Signature;
import java.security.spec.PKCS8EncodedKeySpec;
import java.security.spec.X509EncodedKeySpec;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Collection;
import java.util.Date;
import java.util.List;
import java.util.Objects;
import java.util.TreeSet;
import java.util.UUID;

import org.springframework.stereotype.Service;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.empresarial.auth.application.model.IssuedAccessToken;
import com.empresarial.auth.application.model.VerifiedAccessToken;
import com.empresarial.auth.application.port.out.AccessTokenIssuer;
import com.empresarial.auth.application.port.out.AccessTokenVerifier;
import com.empresarial.auth.domain.valueobject.AuthorizationCode;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jws;
import io.jsonwebtoken.Jwts;
import reactor.core.publisher.Mono;

/** RS256 access-token adapter. Private material is accepted only as external PKCS#8 DER Base64. */
@Service
public final class JwtService implements AccessTokenIssuer, AccessTokenVerifier {
    private static final String ALGORITHM = "RS256";
    private final JwtProperties properties;
    private final Clock clock;
    private final ObjectMapper objectMapper;
    private final PrivateKey privateKey;
    private final PublicKey publicKey;

    public JwtService(JwtProperties properties, Clock clock, ObjectMapper objectMapper) {
        this.properties = properties;
        this.clock = clock;
        this.objectMapper = objectMapper;
        if (!ALGORITHM.equals(properties.algorithm())) {
            throw new IllegalStateException("jwt.algorithm must be RS256");
        }
        if (properties.issuer().isBlank() || properties.audience().isBlank()
                || properties.accessTokenTtlSeconds() < 1 || properties.accessTokenTtlSeconds() > 900) {
            throw new IllegalStateException("JWT issuer, audience and access-token TTL configuration is invalid");
        }
        try {
            KeyFactory keyFactory = KeyFactory.getInstance("RSA");
            this.privateKey = keyFactory.generatePrivate(new PKCS8EncodedKeySpec(decodeKey(properties.privateKeyBase64())));
            this.publicKey = keyFactory.generatePublic(new X509EncodedKeySpec(decodeKey(properties.publicKeyBase64())));
            if (((RSAKey) this.privateKey).getModulus().bitLength() < 2048
                    || ((RSAKey) this.publicKey).getModulus().bitLength() < 2048) {
                throw new IllegalStateException("JWT RSA keys must be at least 2048 bits");
            }
            verifyKeyPair();
        } catch (Exception invalidKey) {
            throw new IllegalStateException("JWT RSA key configuration is invalid or the key pair does not match");
        }
    }

    @Override
    public IssuedAccessToken issue(Long userId, List<String> permissionCodes) {
        if (userId == null || userId < 1) throw new IllegalArgumentException("A positive user id is required");
        Instant issuedAt = clock.instant();
        Instant expiresAt = issuedAt.plusSeconds(properties.accessTokenTtlSeconds());
        List<String> permissions = new TreeSet<>(permissionCodes).stream()
                .map(code -> AuthorizationCode.of(code).value()).toList();
        String token = Jwts.builder()
                .issuer(properties.issuer())
                .audience().add(properties.audience()).and()
                .subject(userId.toString())
                .issuedAt(Date.from(issuedAt))
                .expiration(Date.from(expiresAt))
                .id(UUID.randomUUID().toString())
                .claim("permissions", permissions)
                .signWith(privateKey, Jwts.SIG.RS256)
                .compact();
        return new IssuedAccessToken(token, expiresAt, properties.accessTokenTtlSeconds());
    }

    @Override
    public Mono<VerifiedAccessToken> verify(String token) {
        return Mono.fromCallable(() -> verifyNow(token));
    }

    private VerifiedAccessToken verifyNow(String token) throws IOException {
        if (token == null) throw new IllegalArgumentException("token is missing");
        String[] parts = token.split("\\.", -1);
        if (parts.length != 3) throw new IllegalArgumentException("malformed token");
        for (String part : parts) {
            byte[] decoded = Base64.getUrlDecoder().decode(part);
            if (!Base64.getUrlEncoder().withoutPadding().encodeToString(decoded).equals(part)) {
                throw new IllegalArgumentException("non-canonical token encoding");
            }
        }
        JsonNode header = objectMapper.readTree(Base64.getUrlDecoder().decode(parts[0]));
        if (!ALGORITHM.equals(header.path("alg").asText())) throw new IllegalArgumentException("unsupported algorithm");

        Jws<Claims> signed = Jwts.parser()
                .verifyWith(publicKey)
                .clock(() -> Date.from(clock.instant()))
                .build()
                .parseSignedClaims(token);
        Claims claims = signed.getPayload();
        Instant now = clock.instant();
        if (!properties.issuer().equals(claims.getIssuer()) || !hasAudience(claims.get("aud"))) {
            throw new IllegalArgumentException("issuer or audience mismatch");
        }
        String subject = claims.getSubject();
        if (subject == null || !subject.matches("[1-9][0-9]*") || claims.getId() == null || claims.getId().isBlank()) {
            throw new IllegalArgumentException("required claims are missing");
        }
        Date issuedAt = claims.getIssuedAt();
        Date expiresAt = claims.getExpiration();
        if (issuedAt == null || expiresAt == null || issuedAt.toInstant().isAfter(now)
                || !expiresAt.toInstant().isAfter(now)) {
            throw new IllegalArgumentException("token timestamps are invalid");
        }
        Object rawPermissions = claims.get("permissions");
        if (!(rawPermissions instanceof Collection<?> values)) throw new IllegalArgumentException("permissions claim is missing");
        List<String> permissions = new ArrayList<>();
        for (Object value : values) {
            if (!(value instanceof String code) || !AuthorizationCode.of(code).value().equals(code)) {
                throw new IllegalArgumentException("permissions claim is invalid");
            }
            permissions.add(code);
        }
        return new VerifiedAccessToken(subject, permissions.stream().distinct().toList());
    }

    private boolean hasAudience(Object audienceClaim) {
        if (audienceClaim instanceof String audience) return properties.audience().equals(audience);
        if (audienceClaim instanceof Collection<?> audiences) return audiences.contains(properties.audience());
        return false;
    }

    private byte[] decodeKey(String key) {
        try {
            return Base64.getDecoder().decode(key);
        } catch (IllegalArgumentException invalidBase64) {
            throw new IllegalStateException("JWT key must be Base64 encoded DER");
        }
    }

    private void verifyKeyPair() throws Exception {
        byte[] challenge = UUID.randomUUID().toString().getBytes(java.nio.charset.StandardCharsets.UTF_8);
        Signature signer = Signature.getInstance("SHA256withRSA");
        signer.initSign(privateKey);
        signer.update(challenge);
        byte[] signature = signer.sign();
        Signature verifier = Signature.getInstance("SHA256withRSA");
        verifier.initVerify(publicKey);
        verifier.update(challenge);
        if (!verifier.verify(signature)) throw new IllegalStateException("JWT keys do not match");
    }
}
