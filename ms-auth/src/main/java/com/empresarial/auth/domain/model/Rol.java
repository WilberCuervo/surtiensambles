package com.empresarial.auth.domain.model;

import java.time.Instant;
import java.util.Objects;

import com.empresarial.auth.domain.valueobject.AuthorizationCode;

public record Rol(Long id, AuthorizationCode code, String nombre, String descripcion, boolean activo,
        Instant createdAt, Instant updatedAt) {
    public Rol {
        Objects.requireNonNull(code, "code is required");
        nombre = required(nombre, "name");
        descripcion = optional(descripcion);
        Objects.requireNonNull(createdAt, "createdAt is required");
        Objects.requireNonNull(updatedAt, "updatedAt is required");
    }
    public static Rol create(String code, String name, String description, Instant now) {
        return new Rol(null, AuthorizationCode.of(code), name, description, true, now, now);
    }
    public Rol update(String name, String description, boolean active, Instant now) {
        return new Rol(id, code, name, description, active, createdAt, now);
    }
    public Rol withId(Long value) { return new Rol(value, code, nombre, descripcion, activo, createdAt, updatedAt); }
    private static String required(String value, String field) {
        if (value == null || value.isBlank() || value.trim().length() > 150) throw new IllegalArgumentException(field + " is required and must be at most 150 characters");
        return value.trim();
    }
    private static String optional(String value) {
        if (value != null && value.length() > 500) throw new IllegalArgumentException("description must be at most 500 characters");
        return value == null || value.isBlank() ? null : value.trim();
    }
}
