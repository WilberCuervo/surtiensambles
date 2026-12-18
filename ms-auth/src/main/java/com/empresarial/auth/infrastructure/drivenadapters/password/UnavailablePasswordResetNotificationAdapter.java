package com.empresarial.auth.infrastructure.drivenadapters.password;

import org.springframework.stereotype.Component;

import com.empresarial.auth.application.port.out.PasswordResetNotificationPort;
import reactor.core.publisher.Mono;

/** Fail-closed placeholder until a verified email/SMS delivery provider is configured. */
@Component
public final class UnavailablePasswordResetNotificationAdapter implements PasswordResetNotificationPort {
    @Override public Mono<Void> send(String destination, String rawToken) {
        return Mono.error(new IllegalStateException("Password reset delivery is not configured"));
    }
}
