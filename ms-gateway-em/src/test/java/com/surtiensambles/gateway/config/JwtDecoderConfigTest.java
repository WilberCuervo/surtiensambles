package com.surtiensambles.gateway.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.charset.StandardCharsets;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.PrivateKey;
import java.security.Signature;
import java.time.Instant;
import java.util.Base64;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.security.oauth2.jwt.ReactiveJwtDecoder;

class JwtDecoderConfigTest {

    private static final String ISSUER = "surtiensambles-auth";
    private static final String AUDIENCE = "surtiensambles-erp";

    private KeyPair keyPair;
    private ReactiveJwtDecoder decoder;

    @BeforeEach
    void setUp() throws Exception {
        KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
        generator.initialize(2048);
        keyPair = generator.generateKeyPair();
        decoder = JwtDecoderConfig.createDecoder(
                Base64.getEncoder().encodeToString(keyPair.getPublic().getEncoded()), ISSUER, AUDIENCE);
    }

    @Test
    void acceptsAValidRs256Token() throws Exception {
        assertThat(decoder.decode(rs256Token(keyPair.getPrivate(), Instant.now().plusSeconds(300))).block().getSubject())
                .isEqualTo("7");
    }

    @Test
    void rejectsAnExpiredToken() throws Exception {
        assertThatThrownBy(() -> decoder.decode(rs256Token(keyPair.getPrivate(), Instant.now().minusSeconds(1))).block())
                .isInstanceOf(JwtException.class);
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "surtiensambles-auth|wrong-issuer",
            "surtiensambles-erp|wrong-audience",
            "\"sub\":\"7\"|\"sub\":\"07\"",
            "USER_READ|user_read",
            "\"jti\":\"test-token\"|\"jti\":\"\""
    })
    void rejectsInvalidRequiredClaims(String original, String replacement) throws Exception {
        String payload = payload(Instant.now().plusSeconds(300)).replace(original, replacement);
        String token = rs256Token(keyPair.getPrivate(), payload);
        assertThatThrownBy(() -> decoder.decode(token).block()).isInstanceOf(JwtException.class);
    }

    @Test
    void rejectsATokenSignedByAnotherKey() throws Exception {
        KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
        generator.initialize(2048);
        KeyPair anotherKeyPair = generator.generateKeyPair();

        assertThatThrownBy(() -> decoder.decode(rs256Token(anotherKeyPair.getPrivate(), Instant.now().plusSeconds(300))).block())
                .isInstanceOf(Exception.class);
    }

    @Test
    void rejectsAnHs256Token() throws Exception {
        assertThatThrownBy(() -> decoder.decode(hs256Token(Instant.now().plusSeconds(300))).block())
                .isInstanceOf(Exception.class);
    }

    private String rs256Token(PrivateKey privateKey, Instant expiration) throws Exception {
        return rs256Token(privateKey, payload(expiration));
    }

    private String rs256Token(PrivateKey privateKey, String payload) throws Exception {
        String unsignedToken = encodedHeader("RS256") + "." + encode(payload);
        Signature signature = Signature.getInstance("SHA256withRSA");
        signature.initSign(privateKey);
        signature.update(unsignedToken.getBytes(StandardCharsets.US_ASCII));
        return unsignedToken + "." + Base64.getUrlEncoder().withoutPadding().encodeToString(signature.sign());
    }

    private String hs256Token(Instant expiration) throws Exception {
        String unsignedToken = encodedHeader("HS256") + "." + encode(payload(expiration));
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec("test-only-hmac-key".getBytes(StandardCharsets.US_ASCII), "HmacSHA256"));
        return unsignedToken + "." + Base64.getUrlEncoder().withoutPadding()
                .encodeToString(mac.doFinal(unsignedToken.getBytes(StandardCharsets.US_ASCII)));
    }

    private String encodedHeader(String algorithm) {
        return encode("{\"alg\":\"" + algorithm + "\",\"typ\":\"JWT\"}");
    }

    private String payload(Instant expiration) {
        long now = Instant.now().getEpochSecond();
        return "{\"iss\":\"" + ISSUER + "\",\"aud\":[\"" + AUDIENCE
                + "\"],\"sub\":\"7\",\"jti\":\"test-token\",\"iat\":" + now
                + ",\"exp\":" + expiration.getEpochSecond() + ",\"permissions\":[\"USER_READ\"]}";
    }

    private String encode(String value) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(value.getBytes(StandardCharsets.UTF_8));
    }
}
