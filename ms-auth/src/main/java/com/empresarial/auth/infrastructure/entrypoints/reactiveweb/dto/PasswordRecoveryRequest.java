package com.empresarial.auth.infrastructure.entrypoints.reactiveweb.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

public record PasswordRecoveryRequest(@NotBlank @Email String email) { }
