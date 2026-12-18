package com.empresarial.auth.application.port.in;

import reactor.core.publisher.Mono;

public interface PasswordRecoveryUseCase {
    Mono<Void> requestRecovery(String email);
    Mono<Void> completeRecovery(String token, String newPassword);
}
