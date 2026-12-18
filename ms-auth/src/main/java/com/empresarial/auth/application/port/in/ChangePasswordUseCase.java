package com.empresarial.auth.application.port.in;

import reactor.core.publisher.Mono;

public interface ChangePasswordUseCase {
    Mono<Void> change(Long authenticatedUserId, String currentPassword, String newPassword);
}
