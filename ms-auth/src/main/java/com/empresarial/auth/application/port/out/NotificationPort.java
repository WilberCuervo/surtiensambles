package com.empresarial.auth.application.port.out;

import reactor.core.publisher.Mono;

/** Provider-neutral security notification delivery. */
public interface NotificationPort {
    Mono<Void> sendOtp(String destination, String code);
    Mono<Void> sendEmailVerification(String destination, String token);
}
