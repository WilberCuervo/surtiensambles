package com.empresarial.auth.infrastructure.drivenadapters.postgres.adapter;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Repository;
import com.empresarial.auth.application.port.out.PermissionRepository;
import com.empresarial.auth.domain.exception.RbacErrors;
import com.empresarial.auth.domain.model.Permiso;
import com.empresarial.auth.infrastructure.drivenadapters.postgres.mapper.PermissionMapper;
import com.empresarial.auth.infrastructure.drivenadapters.postgres.repository.PermissionReactiveRepository;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

@Repository
public class PermissionRepositoryAdapter implements PermissionRepository {
    private final PermissionReactiveRepository repository;
    private final PermissionMapper mapper;
    public PermissionRepositoryAdapter(PermissionReactiveRepository repository, PermissionMapper mapper) { this.repository = repository; this.mapper = mapper; }
    @Override public Mono<Permiso> save(Permiso permission) {
        return repository.save(mapper.toEntity(permission)).map(mapper::toDomain)
                .onErrorMap(DataIntegrityViolationException.class, e -> RbacErrors.duplicate("PERMISSION"));
    }
    @Override public Mono<Permiso> findById(Long id) { return repository.findById(id).map(mapper::toDomain); }
    @Override public Mono<Permiso> findByCode(String code) { return repository.findByCode(code).map(mapper::toDomain); }
    @Override public Flux<Permiso> findAll() { return repository.findAll().map(mapper::toDomain); }
    @Override public Flux<Permiso> findByRoleId(Long roleId) { return repository.findByRoleId(roleId).map(mapper::toDomain); }
}
