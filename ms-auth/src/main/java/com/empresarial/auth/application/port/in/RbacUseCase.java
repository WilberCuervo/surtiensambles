package com.empresarial.auth.application.port.in;

import com.empresarial.auth.domain.model.Permiso;
import com.empresarial.auth.domain.model.Rol;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

public interface RbacUseCase extends EffectivePermissionsUseCase {
    Mono<Rol> createRole(String code, String name, String description);
    Mono<Rol> getRole(Long id);
    Mono<Rol> getRoleByCode(String code);
    Flux<Rol> listRoles();
    Mono<Rol> updateRole(Long id, String name, String description, boolean active);
    Mono<Rol> deactivateRole(Long id);
    Mono<Void> assignRole(Long userId, Long roleId);
    Mono<Void> revokeRole(Long userId, Long roleId);
    Flux<Rol> rolesForUser(Long userId);
    Mono<Permiso> createPermission(String code, String name, String description);
    Mono<Permiso> getPermission(Long id);
    Mono<Permiso> getPermissionByCode(String code);
    Flux<Permiso> listPermissions();
    Mono<Permiso> updatePermission(Long id, String name, String description, boolean active);
    Mono<Permiso> deactivatePermission(Long id);
    Mono<Void> associatePermission(Long roleId, Long permissionId);
    Mono<Void> revokePermission(Long roleId, Long permissionId);
    Flux<Permiso> permissionsForRole(Long roleId);
}
