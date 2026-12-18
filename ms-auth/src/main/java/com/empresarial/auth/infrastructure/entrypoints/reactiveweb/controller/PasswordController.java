package com.empresarial.auth.infrastructure.entrypoints.reactiveweb.controller;

import java.security.Principal;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.empresarial.auth.application.port.in.ChangePasswordUseCase;
import com.empresarial.auth.application.port.in.PasswordRecoveryUseCase;
import com.empresarial.auth.infrastructure.entrypoints.reactiveweb.dto.PasswordChangeRequest;
import com.empresarial.auth.infrastructure.entrypoints.reactiveweb.dto.PasswordRecoveryRequest;
import com.empresarial.auth.infrastructure.entrypoints.reactiveweb.dto.PasswordResetRequest;
import jakarta.validation.Valid;
import reactor.core.publisher.Mono;

@RestController
@RequestMapping("/api/auth/password")
public final class PasswordController {
    private static final String NEUTRAL_RECOVERY_RESPONSE =
            "If an eligible account exists, password reset instructions will be sent.";
    private final ChangePasswordUseCase changePassword;
    private final PasswordRecoveryUseCase recovery;

    public PasswordController(ChangePasswordUseCase changePassword, PasswordRecoveryUseCase recovery) {
        this.changePassword = changePassword; this.recovery = recovery;
    }

    @PostMapping("/change")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public Mono<Void> change(@Valid @RequestBody PasswordChangeRequest request, Principal principal) {
        return changePassword.change(Long.parseLong(principal.getName()), request.currentPassword(), request.newPassword());
    }

    @PostMapping("/recovery")
    public Mono<NeutralResponse> requestRecovery(@Valid @RequestBody PasswordRecoveryRequest request) {
        return recovery.requestRecovery(request.email()).thenReturn(new NeutralResponse(NEUTRAL_RECOVERY_RESPONSE));
    }

    @PostMapping("/reset")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public Mono<Void> reset(@Valid @RequestBody PasswordResetRequest request) {
        return recovery.completeRecovery(request.token(), request.newPassword());
    }

    public record NeutralResponse(String message) { }
}
