package com.empresarial.auth.application.port.out;

import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

public interface RolePermissionRepository {
    Mono<Boolean> exists(Long roleId, Long permissionId);
    Mono<Void> add(Long roleId, Long permissionId);
    Mono<Void> remove(Long roleId, Long permissionId);
    Flux<Long> findPermissionIdsByRoleId(Long roleId);
}
