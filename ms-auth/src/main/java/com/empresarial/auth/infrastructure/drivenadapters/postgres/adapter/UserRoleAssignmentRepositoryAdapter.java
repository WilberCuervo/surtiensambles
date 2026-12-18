package com.empresarial.auth.infrastructure.drivenadapters.postgres.adapter;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Repository;
import com.empresarial.auth.application.port.out.UserRoleAssignmentRepository;
import com.empresarial.auth.domain.exception.RbacErrors;
import com.empresarial.auth.infrastructure.drivenadapters.postgres.repository.UsuarioRolReactiveRepository;
import reactor.core.publisher.Mono;

@Repository
public class UserRoleAssignmentRepositoryAdapter implements UserRoleAssignmentRepository {
    private final UsuarioRolReactiveRepository repository;
    public UserRoleAssignmentRepositoryAdapter(UsuarioRolReactiveRepository repository) { this.repository = repository; }
    @Override public Mono<Boolean> exists(Long userId, Long roleId) { return repository.existsLink(userId, roleId); }
    @Override public Mono<Void> add(Long userId, Long roleId) {
        return repository.insertLink(userId, roleId).then()
                .onErrorMap(DataIntegrityViolationException.class, e -> RbacErrors.relationExists());
    }
    @Override public Mono<Void> remove(Long userId, Long roleId) {
        return repository.deleteLink(userId, roleId).flatMap(count -> count == 0 ? Mono.error(RbacErrors.relationMissing()) : Mono.empty());
    }
}
