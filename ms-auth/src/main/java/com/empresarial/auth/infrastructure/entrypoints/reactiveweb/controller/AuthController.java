package com.empresarial.auth.infrastructure.entrypoints.reactiveweb.controller;

import java.security.Principal;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.http.HttpStatus;
import java.util.List;
import java.util.UUID;

import com.empresarial.auth.application.port.in.GetUserUseCase;
import com.empresarial.auth.application.port.in.RegisterUserUseCase;
import com.empresarial.auth.infrastructure.entrypoints.reactiveweb.dto.AuthResponse;
import com.empresarial.auth.infrastructure.entrypoints.reactiveweb.dto.LoginRequest;
import com.empresarial.auth.infrastructure.entrypoints.reactiveweb.dto.UsuarioRequest;
import com.empresarial.auth.infrastructure.entrypoints.reactiveweb.dto.UsuarioResponse;
import com.empresarial.auth.infrastructure.entrypoints.reactiveweb.mapper.UsuarioWebMapper;
import com.empresarial.auth.application.port.in.AuthenticateUserUseCase;
import com.empresarial.auth.application.port.in.SessionUseCase;
import com.empresarial.auth.application.model.SessionView;
import com.empresarial.auth.infrastructure.entrypoints.reactiveweb.dto.RefreshRequest;
import com.empresarial.auth.infrastructure.entrypoints.reactiveweb.dto.EmailVerificationRequest;
import com.empresarial.auth.infrastructure.entrypoints.reactiveweb.dto.EmailVerificationConfirmRequest;
import com.empresarial.auth.infrastructure.entrypoints.reactiveweb.dto.EmailVerificationResponse;

import jakarta.validation.Valid;
import reactor.core.publisher.Mono;

@RestController
@RequestMapping("/api/auth")
public class AuthController {
    private final RegisterUserUseCase registerUserUseCase;
    private final GetUserUseCase getUserUseCase;
    private final UsuarioWebMapper userMapper;
    private final AuthenticateUserUseCase authenticateUser;
    private final SessionUseCase sessions;
    private final com.empresarial.auth.application.usecase.auth.VerifyEmailUseCase emailVerification;
    private final com.empresarial.auth.application.service.MfaService mfa;

    public AuthController(RegisterUserUseCase registerUserUseCase, GetUserUseCase getUserUseCase,
            UsuarioWebMapper userMapper, AuthenticateUserUseCase authenticateUser, SessionUseCase sessions,
            com.empresarial.auth.application.usecase.auth.VerifyEmailUseCase emailVerification,
            com.empresarial.auth.application.service.MfaService mfa) {
        this.registerUserUseCase = registerUserUseCase;
        this.getUserUseCase = getUserUseCase;
        this.userMapper = userMapper;
        this.authenticateUser = authenticateUser;
        this.sessions = sessions;
        this.emailVerification = emailVerification;
        this.mfa = mfa;
    }

    @PostMapping("/email/verification")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public Mono<Void> requestEmailVerification(@Valid @RequestBody EmailVerificationRequest request) {
        return emailVerification.request(request.email());
    }

    @PostMapping("/email/verification/confirm")
    public Mono<EmailVerificationResponse> confirmEmailVerification(@Valid @RequestBody EmailVerificationConfirmRequest request) {
        return emailVerification.confirm(request.token()).map(EmailVerificationResponse::new);
    }

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public Mono<UsuarioResponse> register(@Valid @RequestBody UsuarioRequest request) {
        return registerUserUseCase.execute(userMapper.toRegistrationCommand(request))
                .map(userMapper::toResponse);
    }

    @PostMapping("/login")
    public Mono<AuthResponse> login(@Valid @RequestBody LoginRequest request) {
        return authenticateUser.authenticate(request.getUsername(), request.getPassword())
                .map(result -> new AuthResponse(result.accessToken(), "Bearer", result.expiresAt(), result.expiresInSeconds(),
                        result.refreshToken(), result.refreshExpiresAt(), result.sessionId(), result.challengeId(), result.mfaRequired()));
    }

    @PostMapping("/mfa/verify")
    public Mono<AuthResponse> verifyMfa(@Valid @RequestBody com.empresarial.auth.infrastructure.entrypoints.reactiveweb.dto.MfaVerifyRequest request) {
        return mfa.verify(request.challengeId(), request.code()).map(result -> new AuthResponse(result.accessToken(), "Bearer",
                result.expiresAt(), result.expiresInSeconds(), result.refreshToken(), result.refreshExpiresAt(), result.sessionId()));
    }

    @PostMapping("/mfa/resend")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public Mono<Void> resendMfa(@Valid @RequestBody com.empresarial.auth.infrastructure.entrypoints.reactiveweb.dto.MfaResendRequest request) {
        return mfa.resend(request.challengeId());
    }

    @PostMapping("/refresh")
    public Mono<AuthResponse> refresh(@Valid @RequestBody RefreshRequest request) {
        return sessions.refresh(request.refreshToken()).map(result -> new AuthResponse(result.accessToken(), "Bearer",
                result.accessExpiresAt(), result.accessExpiresInSeconds(), result.refreshToken(),
                result.refreshExpiresAt(), result.sessionId()));
    }

    @PostMapping("/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public Mono<Void> logout(@Valid @RequestBody RefreshRequest request, Principal principal) {
        return sessions.logout(request.refreshToken(), authenticatedUserId(principal));
    }

    @PostMapping("/logout-all")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public Mono<Void> logoutAll(Principal principal) {
        return sessions.revokeAll(authenticatedUserId(principal));
    }

    @GetMapping("/sessions")
    public Mono<List<SessionView>> sessions(Principal principal) {
        return sessions.listSessions(authenticatedUserId(principal));
    }

    @DeleteMapping("/sessions/{sessionId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public Mono<Void> revokeSession(@PathVariable UUID sessionId, Principal principal) {
        return sessions.revokeSession(sessionId, authenticatedUserId(principal));
    }

    @GetMapping("/profile")
    public Mono<UsuarioResponse> profile(Principal principal) {
        return getUserUseCase.execute(authenticatedUserId(principal)).map(userMapper::toResponse);
    }

    private Long authenticatedUserId(Principal principal) { return Long.parseLong(principal.getName()); }
}
