package com.empresarial.auth.domain.valueobject;

import java.util.Locale;
import java.util.Objects;

public record Username(String value) {
    public Username {
        Objects.requireNonNull(value, "username is required");
        value = value.trim().toLowerCase(Locale.ROOT);
        if (value.isEmpty() || value.length() > 100) {
            throw new IllegalArgumentException("username must contain between 1 and 100 characters");
        }
    }

    public static Username of(String value) {
        return new Username(value);
    }
}
