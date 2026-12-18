package com.empresarial.auth.domain.valueobject;

import java.util.Locale;
import java.util.Objects;
import java.util.regex.Pattern;

/** Stable identifier for roles and permissions. */
public record AuthorizationCode(String value) {
    private static final Pattern VALID = Pattern.compile("[A-Z][A-Z0-9]*(?:_[A-Z0-9]+)*");

    public AuthorizationCode {
        Objects.requireNonNull(value, "code is required");
        value = value.trim().toUpperCase(Locale.ROOT);
        if (value.length() > 100 || !VALID.matcher(value).matches()) {
            throw new IllegalArgumentException("Code must contain letters, digits and single underscores");
        }
    }

    public static AuthorizationCode of(String value) { return new AuthorizationCode(value); }
}
