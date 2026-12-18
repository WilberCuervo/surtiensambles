package com.empresarial.auth.infrastructure.entrypoints.reactiveweb.dto;
import java.util.UUID;
import jakarta.validation.constraints.NotNull;
public record MfaResendRequest(@NotNull UUID challengeId) { }
