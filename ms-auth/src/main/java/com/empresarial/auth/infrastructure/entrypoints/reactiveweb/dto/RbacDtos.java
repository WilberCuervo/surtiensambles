package com.empresarial.auth.infrastructure.entrypoints.reactiveweb.dto;

import java.time.Instant;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public final class RbacDtos {
    private RbacDtos() { }
    public record CreateRequest(@NotBlank @Size(max=100) String code, @NotBlank @Size(max=150) String nombre,
            @Size(max=500) String descripcion) { }
    public record UpdateRequest(@NotBlank @Size(max=150) String nombre, @Size(max=500) String descripcion,
            boolean activo) { }
    public record RoleResponse(Long id, String code, String nombre, String descripcion, boolean activo,
            Instant createdAt, Instant updatedAt) { }
    public record PermissionResponse(Long id, String code, String nombre, String descripcion, boolean activo,
            Instant createdAt, Instant updatedAt) { }
}
