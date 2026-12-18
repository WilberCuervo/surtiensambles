package com.empresarial.auth.application.port.out;

import com.empresarial.auth.domain.model.Rol;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

public interface RolRepository {
    Mono<Rol> findByCode(String code);
    Mono<Rol> save(Rol role);
    Mono<Rol> findById(Long id);
    Flux<Rol> findAll();
}
