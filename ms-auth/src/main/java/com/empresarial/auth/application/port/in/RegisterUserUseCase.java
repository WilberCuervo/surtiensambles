package com.empresarial.auth.application.port.in;

import com.empresarial.auth.application.usecase.identity.RegisterUserCommand;
import com.empresarial.auth.domain.model.Usuario;

import reactor.core.publisher.Mono;

public interface RegisterUserUseCase {
    Mono<Usuario> execute(RegisterUserCommand command);
}
