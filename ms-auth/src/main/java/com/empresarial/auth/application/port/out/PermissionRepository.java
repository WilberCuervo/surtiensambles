package com.empresarial.auth.application.port.out;

import com.empresarial.auth.domain.model.Permiso;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

public interface PermissionRepository {
    Mono<Permiso> save(Permiso permission);
    Mono<Permiso> findById(Long id);
    Mono<Permiso> findByCode(String code);
    Flux<Permiso> findAll();
    Flux<Permiso> findByRoleId(Long roleId);
}
