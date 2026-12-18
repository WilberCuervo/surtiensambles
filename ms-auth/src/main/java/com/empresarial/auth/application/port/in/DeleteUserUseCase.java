package com.empresarial.auth.application.port.in;

import reactor.core.publisher.Mono;

/** Logically deletes the identity identified by the validated JWT subject. */
public interface DeleteUserUseCase {
    Mono<Void> execute(Long authenticatedUserId);
}
