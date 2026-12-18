package com.empresarial.auth.application.service;

import java.time.Clock;
import java.time.Instant;

import com.empresarial.auth.application.port.in.RbacUseCase;
import com.empresarial.auth.application.port.out.PermissionRepository;
import com.empresarial.auth.application.port.out.RolRepository;
import com.empresarial.auth.application.port.out.RolePermissionRepository;
import com.empresarial.auth.application.port.out.TransactionRunner;
import com.empresarial.auth.application.port.out.UsuarioRepository;
import com.empresarial.auth.application.port.out.UsuarioRolRepository;
import com.empresarial.auth.application.port.out.UserRoleAssignmentRepository;
import com.empresarial.auth.domain.exception.RbacErrors;
import com.empresarial.auth.domain.model.Permiso;
import com.empresarial.auth.domain.model.Rol;
import com.empresarial.auth.domain.valueobject.AccountStatus;
import com.empresarial.auth.domain.valueobject.AuthorizationCode;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/** Coordinates RBAC rules through ports; no persistence or HTTP types leak into this layer. */
public class RbacService implements RbacUseCase {
    private final RolRepository roles;
    private final PermissionRepository permissions;
    private final UsuarioRepository users;
    private final UsuarioRolRepository userRoles;
    private final UserRoleAssignmentRepository assignments;
    private final RolePermissionRepository rolePermissions;
    private final TransactionRunner transactions;
    private final Clock clock;

    public RbacService(RolRepository roles, PermissionRepository permissions, UsuarioRepository users,
            UsuarioRolRepository userRoles, UserRoleAssignmentRepository assignments,
            RolePermissionRepository rolePermissions, TransactionRunner transactions, Clock clock) {
        this.roles = roles; this.permissions = permissions; this.users = users; this.userRoles = userRoles;
        this.assignments = assignments; this.rolePermissions = rolePermissions; this.transactions = transactions; this.clock = clock;
    }

    @Override public Mono<Rol> createRole(String code, String name, String description) {
        final String normalized = AuthorizationCode.of(code).value();
        final Rol role = Rol.create(normalized, name, description, Instant.now(clock));
        return roles.findByCode(normalized).flatMap(existing -> Mono.<Rol>error(RbacErrors.duplicate("ROLE")))
                .switchIfEmpty(Mono.defer(() -> roles.save(role)));
    }
    @Override public Mono<Rol> getRole(Long id) { return roles.findById(id).switchIfEmpty(Mono.error(RbacErrors.notFound("ROLE"))); }
    @Override public Mono<Rol> getRoleByCode(String code) {
        final String normalized = AuthorizationCode.of(code).value();
        return roles.findByCode(normalized).switchIfEmpty(Mono.error(RbacErrors.notFound("ROLE")));
    }
    @Override public Flux<Rol> listRoles() { return roles.findAll(); }
    @Override public Mono<Rol> updateRole(Long id, String name, String description, boolean active) {
        return getRole(id).flatMap(role -> roles.save(role.update(name, description, active, Instant.now(clock))));
    }
    @Override public Mono<Rol> deactivateRole(Long id) {
        return getRole(id).flatMap(role -> roles.save(role.update(role.nombre(), role.descripcion(), false, Instant.now(clock))));
    }

    @Override public Mono<Void> assignRole(Long userId, Long roleId) {
        return transactions.inTransaction(requireUserCanReceiveRole(userId)
                .then(Mono.defer(() -> getRole(roleId))).flatMap(role -> {
                    if (!role.activo()) return Mono.error(RbacErrors.inactive("ROLE"));
                    return assignments.exists(userId, roleId).flatMap(exists -> exists
                            ? Mono.error(RbacErrors.relationExists()) : assignments.add(userId, roleId));
                }));
    }
    private Mono<Void> requireUserCanReceiveRole(Long userId) {
        return users.findById(userId).switchIfEmpty(Mono.error(RbacErrors.notFound("USER"))).flatMap(user ->
                user.getStatus() == AccountStatus.DELETED ? Mono.error(RbacErrors.deletedUser()) : Mono.empty());
    }
    @Override public Mono<Void> revokeRole(Long userId, Long roleId) {
        return transactions.inTransaction(assignments.exists(userId, roleId).flatMap(exists -> exists
                ? assignments.remove(userId, roleId) : Mono.error(RbacErrors.relationMissing())));
    }
    @Override public Flux<Rol> rolesForUser(Long userId) {
        return users.findById(userId).switchIfEmpty(Mono.error(RbacErrors.notFound("USER")))
                .flatMapMany(user -> user.getStatus() == AccountStatus.DELETED ? Flux.empty()
                        : userRoles.findByUsuarioId(userId).flatMap(link -> roles.findById(link.getRolId()))
                                .filter(Rol::activo));
    }

    @Override public Mono<Permiso> createPermission(String code, String name, String description) {
        final String normalized = AuthorizationCode.of(code).value();
        final Permiso permission = Permiso.create(normalized, name, description, Instant.now(clock));
        return permissions.findByCode(normalized).flatMap(existing -> Mono.<Permiso>error(RbacErrors.duplicate("PERMISSION")))
                .switchIfEmpty(Mono.defer(() -> permissions.save(permission)));
    }
    @Override public Mono<Permiso> getPermission(Long id) { return permissions.findById(id).switchIfEmpty(Mono.error(RbacErrors.notFound("PERMISSION"))); }
    @Override public Mono<Permiso> getPermissionByCode(String code) {
        final String normalized = AuthorizationCode.of(code).value();
        return permissions.findByCode(normalized).switchIfEmpty(Mono.error(RbacErrors.notFound("PERMISSION")));
    }
    @Override public Flux<Permiso> listPermissions() { return permissions.findAll(); }
    @Override public Mono<Permiso> updatePermission(Long id, String name, String description, boolean active) {
        return getPermission(id).flatMap(permission -> permissions.save(permission.update(name, description, active, Instant.now(clock))));
    }
    @Override public Mono<Permiso> deactivatePermission(Long id) {
        return getPermission(id).flatMap(permission -> permissions.save(permission.update(permission.nombre(), permission.descripcion(), false, Instant.now(clock))));
    }
    @Override public Mono<Void> associatePermission(Long roleId, Long permissionId) {
        return transactions.inTransaction(getRole(roleId).flatMap(role -> {
            if (!role.activo()) return Mono.error(RbacErrors.inactive("ROLE"));
            return getPermission(permissionId).flatMap(permission -> {
                if (!permission.activo()) return Mono.error(RbacErrors.inactive("PERMISSION"));
                return rolePermissions.exists(roleId, permissionId).flatMap(exists -> exists
                        ? Mono.error(RbacErrors.relationExists()) : rolePermissions.add(roleId, permissionId));
            });
        }));
    }
    @Override public Mono<Void> revokePermission(Long roleId, Long permissionId) {
        return transactions.inTransaction(rolePermissions.exists(roleId, permissionId).flatMap(exists -> exists
                ? rolePermissions.remove(roleId, permissionId) : Mono.error(RbacErrors.relationMissing())));
    }
    @Override public Flux<Permiso> permissionsForRole(Long roleId) {
        return getRole(roleId).flatMapMany(role -> permissions.findByRoleId(roleId));
    }
    @Override public Flux<Permiso> effectivePermissions(Long userId) {
        return users.findById(userId).switchIfEmpty(Mono.error(RbacErrors.notFound("USER")))
                .flatMapMany(user -> user.getStatus() == AccountStatus.DELETED ? Flux.empty()
                        : userRoles.findByUsuarioId(userId)
                                .flatMap(link -> roles.findById(link.getRolId())
                                        .filter(Rol::activo)
                                        .flatMapMany(role -> rolePermissions.findPermissionIdsByRoleId(role.id())
                                                .flatMap(permissions::findById)
                                                .filter(Permiso::activo)))
                                .distinct(permission -> permission.code().value()));
    }
}
