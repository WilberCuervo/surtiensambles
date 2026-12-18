package com.surtiensambles.gateway.config;

import java.security.KeyFactory;
import java.security.PublicKey;
import java.security.interfaces.RSAPublicKey;
import java.security.spec.X509EncodedKeySpec;
import java.util.Base64;
import java.util.Collection;
import java.time.Instant;
import java.time.Duration;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtIssuerValidator;
import org.springframework.security.oauth2.jwt.JwtTimestampValidator;
import org.springframework.security.oauth2.jwt.NimbusReactiveJwtDecoder;
import org.springframework.security.oauth2.jwt.ReactiveJwtDecoder;

@Configuration
public class JwtDecoderConfig {

    private static final OAuth2Error INVALID_TOKEN = new OAuth2Error("invalid_token", "Invalid access token", null);

    @Bean
    public ReactiveJwtDecoder reactiveJwtDecoder(
            @Value("${jwt.public-key}") String publicKeyBase64,
            @Value("${jwt.issuer}") String issuer,
            @Value("${jwt.audience}") String audience) {
        return createDecoder(publicKeyBase64, issuer, audience);
    }

    static ReactiveJwtDecoder createDecoder(String publicKeyBase64, String issuer, String audience) {
        if (isBlank(publicKeyBase64) || isBlank(issuer) || isBlank(audience)) {
            throw new IllegalStateException("JWT public key, issuer and audience must be configured");
        }

        NimbusReactiveJwtDecoder decoder = NimbusReactiveJwtDecoder.withPublicKey(toRsaPublicKey(publicKeyBase64))
                .signatureAlgorithm(SignatureAlgorithm.RS256)
                .build();
        decoder.setJwtValidator(new DelegatingOAuth2TokenValidator<>(
                new JwtIssuerValidator(issuer),
                new JwtTimestampValidator(Duration.ZERO),
                audienceValidator(audience),
                requiredClaimsValidator()));
        return decoder;
    }

    private static RSAPublicKey toRsaPublicKey(String publicKeyBase64) {
        try {
            byte[] encodedKey = Base64.getDecoder().decode(publicKeyBase64);
            PublicKey publicKey = KeyFactory.getInstance("RSA").generatePublic(new X509EncodedKeySpec(encodedKey));
            if (!(publicKey instanceof RSAPublicKey rsaPublicKey) || rsaPublicKey.getModulus().bitLength() < 2048) {
                throw new IllegalStateException("JWT public key must be an RSA key of at least 2048 bits");
            }
            return rsaPublicKey;
        } catch (IllegalArgumentException exception) {
            throw new IllegalStateException("JWT public key must be Base64-encoded X.509 DER", exception);
        } catch (Exception exception) {
            throw new IllegalStateException("JWT public key is invalid", exception);
        }
    }

    private static OAuth2TokenValidator<Jwt> audienceValidator(String audience) {
        return jwt -> jwt.getAudience() != null && jwt.getAudience().contains(audience)
                ? OAuth2TokenValidatorResult.success()
                : OAuth2TokenValidatorResult.failure(INVALID_TOKEN);
    }

    private static OAuth2TokenValidator<Jwt> requiredClaimsValidator() {
        return jwt -> isPositiveNumber(jwt.getSubject())
                && !isBlank(jwt.getId())
                && jwt.getIssuedAt() != null && !jwt.getIssuedAt().isAfter(Instant.now())
                && jwt.getExpiresAt() != null && jwt.getExpiresAt().isAfter(Instant.now())
                && validPermissions(jwt.getClaim("permissions"))
                ? OAuth2TokenValidatorResult.success()
                : OAuth2TokenValidatorResult.failure(INVALID_TOKEN);
    }

    private static boolean isPositiveNumber(String value) {
        try {
            return value != null && value.matches("[1-9][0-9]*") && Long.parseLong(value) > 0;
        } catch (NumberFormatException exception) {
            return false;
        }
    }

    private static boolean validPermissions(Object permissions) {
        return permissions instanceof Collection<?> values
                && values.stream().allMatch(value -> value instanceof String permission
                        && permission.length() <= 100 && permission.matches("[A-Z][A-Z0-9]*(?:_[A-Z0-9]+)*"));
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
