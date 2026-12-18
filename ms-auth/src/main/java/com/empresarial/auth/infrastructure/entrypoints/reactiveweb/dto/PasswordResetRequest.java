package com.empresarial.auth.infrastructure.entrypoints.reactiveweb.dto;

import jakarta.validation.constraints.NotBlank;

public record PasswordResetRequest(@NotBlank String token, @NotBlank String newPassword) { }
