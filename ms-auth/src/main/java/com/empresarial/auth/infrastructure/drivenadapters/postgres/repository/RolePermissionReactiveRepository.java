package com.empresarial.auth.infrastructure.drivenadapters.postgres.repository;

import org.springframework.data.r2dbc.repository.Modifying;
import org.springframework.data.r2dbc.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.data.repository.reactive.ReactiveCrudRepository;
import org.springframework.stereotype.Repository;
import com.empresarial.auth.infrastructure.drivenadapters.postgres.entity.RolePermissionEntity;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

@Repository
public interface RolePermissionReactiveRepository extends ReactiveCrudRepository<RolePermissionEntity, Long> {
    @Query("SELECT EXISTS(SELECT 1 FROM rol_permiso WHERE rol_id=:roleId AND permiso_id=:permissionId)")
    Mono<Boolean> exists(@Param("roleId") Long roleId, @Param("permissionId") Long permissionId);
    @Modifying @Query("INSERT INTO rol_permiso (rol_id, permiso_id) VALUES (:roleId, :permissionId)")
    Mono<Integer> insert(@Param("roleId") Long roleId, @Param("permissionId") Long permissionId);
    @Modifying @Query("DELETE FROM rol_permiso WHERE rol_id=:roleId AND permiso_id=:permissionId")
    Mono<Integer> deleteLink(@Param("roleId") Long roleId, @Param("permissionId") Long permissionId);
    @Query("SELECT permiso_id FROM rol_permiso WHERE rol_id=:roleId ORDER BY permiso_id")
    Flux<Long> findPermissionIdsByRoleId(@Param("roleId") Long roleId);
}
