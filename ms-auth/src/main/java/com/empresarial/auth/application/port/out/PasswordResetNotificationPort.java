package com.empresarial.auth.application.port.out;

import reactor.core.publisher.Mono;

/** Delivers a reset token through a verified channel; implementations must never log the token. */
public interface PasswordResetNotificationPort {
    Mono<Void> send(String destination, String rawToken);
}
