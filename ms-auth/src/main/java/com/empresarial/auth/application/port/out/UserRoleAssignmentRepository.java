package com.empresarial.auth.application.port.out;

import reactor.core.publisher.Mono;

public interface UserRoleAssignmentRepository {
    Mono<Boolean> exists(Long userId, Long roleId);
    Mono<Void> add(Long userId, Long roleId);
    Mono<Void> remove(Long userId, Long roleId);
}
