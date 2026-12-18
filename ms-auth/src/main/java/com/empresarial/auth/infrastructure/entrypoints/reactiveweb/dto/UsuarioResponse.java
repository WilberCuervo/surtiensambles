package com.empresarial.auth.infrastructure.entrypoints.reactiveweb.dto;

import java.time.Instant;

import lombok.Builder;
import lombok.Getter;

@Getter
@Builder
public class UsuarioResponse {
    private Long id;
    private String username;
    private String email;
    private String status;
    private Instant emailVerifiedAt;
    private Instant createdAt;
    private Instant updatedAt;
}
