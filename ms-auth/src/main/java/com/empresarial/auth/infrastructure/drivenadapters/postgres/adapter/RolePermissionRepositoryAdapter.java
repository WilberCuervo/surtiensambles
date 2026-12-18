package com.empresarial.auth.infrastructure.drivenadapters.postgres.adapter;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Repository;
import com.empresarial.auth.application.port.out.RolePermissionRepository;
import com.empresarial.auth.domain.exception.RbacErrors;
import com.empresarial.auth.infrastructure.drivenadapters.postgres.repository.RolePermissionReactiveRepository;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

@Repository
public class RolePermissionRepositoryAdapter implements RolePermissionRepository {
    private final RolePermissionReactiveRepository repository;
    public RolePermissionRepositoryAdapter(RolePermissionReactiveRepository repository) { this.repository = repository; }
    @Override public Mono<Boolean> exists(Long roleId, Long permissionId) { return repository.exists(roleId, permissionId); }
    @Override public Mono<Void> add(Long roleId, Long permissionId) {
        return repository.insert(roleId, permissionId).then()
                .onErrorMap(DataIntegrityViolationException.class, e -> RbacErrors.relationExists());
    }
    @Override public Mono<Void> remove(Long roleId, Long permissionId) {
        return repository.deleteLink(roleId, permissionId).flatMap(count -> count == 0 ? Mono.error(RbacErrors.relationMissing()) : Mono.empty());
    }
    @Override public Flux<Long> findPermissionIdsByRoleId(Long roleId) { return repository.findPermissionIdsByRoleId(roleId); }
}
