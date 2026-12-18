package com.empresarial.auth.application.port.in;

import com.empresarial.auth.application.usecase.identity.UpdateUserCommand;
import com.empresarial.auth.domain.model.Usuario;

import reactor.core.publisher.Mono;

public interface UpdateUserUseCase {
    Mono<Usuario> execute(Long authenticatedUserId, UpdateUserCommand command);
}
