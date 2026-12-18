package com.empresarial.auth.infrastructure.helpers.security;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

@Validated
@ConfigurationProperties(prefix = "session")
public record SessionProperties(
        @Min(1) @Max(365) int absoluteTtlDays,
        @Min(1) @Max(365) int refreshTokenTtlDays) {
    public SessionProperties {
        if (refreshTokenTtlDays > absoluteTtlDays) {
            throw new IllegalArgumentException("session.refresh-token-ttl-days cannot exceed session.absolute-ttl-days");
        }
    }
}
