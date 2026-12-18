package com.empresarial.auth.infrastructure.helpers.security;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;

@Validated
@ConfigurationProperties(prefix = "jwt")
public record JwtProperties(
        @NotBlank String issuer,
        @NotBlank String audience,
        @NotBlank String algorithm,
        @Min(1) @Max(900) long accessTokenTtlSeconds,
        @NotBlank String privateKeyBase64,
        @NotBlank String publicKeyBase64) { }
