package com.empresarial.auth.application.port.out;

import com.empresarial.auth.domain.model.Usuario;

import reactor.core.publisher.Mono;

public interface UsuarioRepository {

    Mono<Usuario> save(Usuario usuario);

    Mono<Usuario> update(Usuario usuario);

    Mono<Usuario> findById(Long id);

    Mono<Usuario> findByUsername(String username);

    Mono<Usuario> findByEmail(String email);

    Mono<Boolean> existsByUsername(String username);

    Mono<Boolean> existsByEmail(String email);

    Mono<Boolean> existsByUsernameAndIdNot(String username, Long id);

    Mono<Boolean> existsByEmailAndIdNot(String email, Long id);

}
