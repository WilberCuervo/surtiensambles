package com.empresarial.auth.application.port.in;

import com.empresarial.auth.domain.model.Usuario;

import reactor.core.publisher.Mono;

/** Retrieves the identity identified by the validated JWT subject. */
public interface GetUserUseCase {
    Mono<Usuario> execute(Long authenticatedUserId);
}
