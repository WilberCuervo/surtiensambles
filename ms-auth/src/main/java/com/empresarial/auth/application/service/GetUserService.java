package com.empresarial.auth.application.service;

import com.empresarial.auth.application.port.in.GetUserUseCase;
import com.empresarial.auth.application.port.out.UsuarioRepository;
import com.empresarial.auth.domain.exception.IdentityNotFoundException;
import com.empresarial.auth.domain.model.Usuario;

import reactor.core.publisher.Mono;

public final class GetUserService implements GetUserUseCase {
    private final UsuarioRepository users;

    public GetUserService(UsuarioRepository users) { this.users = users; }

    @Override
    public Mono<Usuario> execute(Long authenticatedUserId) {
        return users.findById(authenticatedUserId)
                .filter(user -> user.getStatus() != com.empresarial.auth.domain.valueobject.AccountStatus.DELETED)
                .switchIfEmpty(Mono.error(new IdentityNotFoundException()));
    }
}
