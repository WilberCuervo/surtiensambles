package com.empresarial.auth.infrastructure.drivenadapters.postgres.repository;

import org.springframework.data.r2dbc.repository.Query;
import org.springframework.data.repository.reactive.ReactiveCrudRepository;
import org.springframework.stereotype.Repository;
import com.empresarial.auth.infrastructure.drivenadapters.postgres.entity.PermissionEntity;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

@Repository
public interface PermissionReactiveRepository extends ReactiveCrudRepository<PermissionEntity, Long> {
    Mono<PermissionEntity> findByCode(String code);
    @Query("SELECT p.* FROM permiso p JOIN rol_permiso rp ON rp.permiso_id=p.id WHERE rp.rol_id=:roleId ORDER BY p.id")
    Flux<PermissionEntity> findByRoleId(Long roleId);
}
