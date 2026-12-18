package com.empresarial.auth.infrastructure.entrypoints.reactiveweb.controller;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.security.access.prepost.PreAuthorize;
import com.empresarial.auth.application.port.in.RbacUseCase;
import com.empresarial.auth.domain.model.Permiso;
import com.empresarial.auth.domain.model.Rol;
import com.empresarial.auth.infrastructure.entrypoints.reactiveweb.dto.RbacDtos.PermissionResponse;
import com.empresarial.auth.infrastructure.entrypoints.reactiveweb.dto.RbacDtos.RoleResponse;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

@RestController @RequestMapping("/api/users/{userId}")
public class UserAuthorizationController {
    private final RbacUseCase rbac;
    public UserAuthorizationController(RbacUseCase rbac) { this.rbac = rbac; }
    @PutMapping("/roles/{roleId}") @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasAuthority(T(com.empresarial.auth.infrastructure.helpers.security.RbacAuthorities).USER_ROLE_MANAGE)")
    public Mono<Void> assign(@PathVariable Long userId, @PathVariable Long roleId) { return rbac.assignRole(userId, roleId); }
    @DeleteMapping("/roles/{roleId}") @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasAuthority(T(com.empresarial.auth.infrastructure.helpers.security.RbacAuthorities).USER_ROLE_MANAGE)")
    public Mono<Void> revoke(@PathVariable Long userId, @PathVariable Long roleId) { return rbac.revokeRole(userId, roleId); }
    @GetMapping("/roles") @PreAuthorize("hasAuthority(T(com.empresarial.auth.infrastructure.helpers.security.RbacAuthorities).USER_READ)")
    public Flux<RoleResponse> roles(@PathVariable Long userId) { return rbac.rolesForUser(userId).map(this::role); }
    @GetMapping("/permissions") @PreAuthorize("hasAuthority(T(com.empresarial.auth.infrastructure.helpers.security.RbacAuthorities).USER_READ)")
    public Flux<PermissionResponse> permissions(@PathVariable Long userId) { return rbac.effectivePermissions(userId).map(this::permission); }
    private RoleResponse role(Rol value) { return new RoleResponse(value.id(), value.code().value(), value.nombre(), value.descripcion(), value.activo(), value.createdAt(), value.updatedAt()); }
    private PermissionResponse permission(Permiso value) { return new PermissionResponse(value.id(), value.code().value(), value.nombre(), value.descripcion(), value.activo(), value.createdAt(), value.updatedAt()); }
}
