package com.empresarial.auth.domain.model;

import java.time.Instant;
import java.util.Objects;

import com.empresarial.auth.domain.valueobject.AuthorizationCode;

public record Permiso(Long id, AuthorizationCode code, String nombre, String descripcion, boolean activo,
        Instant createdAt, Instant updatedAt) {
    public Permiso {
        Objects.requireNonNull(code, "code is required");
        if (nombre == null || nombre.isBlank() || nombre.trim().length() > 150) throw new IllegalArgumentException("name is required and must be at most 150 characters");
        nombre = nombre.trim();
        if (descripcion != null && descripcion.length() > 500) throw new IllegalArgumentException("description must be at most 500 characters");
        descripcion = descripcion == null || descripcion.isBlank() ? null : descripcion.trim();
        Objects.requireNonNull(createdAt, "createdAt is required");
        Objects.requireNonNull(updatedAt, "updatedAt is required");
    }
    public static Permiso create(String code, String name, String description, Instant now) {
        return new Permiso(null, AuthorizationCode.of(code), name, description, true, now, now);
    }
    public Permiso update(String name, String description, boolean active, Instant now) {
        return new Permiso(id, code, name, description, active, createdAt, now);
    }
    public Permiso withId(Long value) { return new Permiso(value, code, nombre, descripcion, activo, createdAt, updatedAt); }
}
