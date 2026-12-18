package com.empresarial.auth.infrastructure.entrypoints.reactiveweb.dto;
import java.util.UUID;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
public record MfaVerifyRequest(@NotNull UUID challengeId, @NotBlank String code) { }
