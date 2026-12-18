package com.empresarial.auth.infrastructure.entrypoints.reactiveweb.controller;

import org.springframework.http.HttpStatus;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.security.access.prepost.PreAuthorize;
import jakarta.validation.Valid;
import com.empresarial.auth.application.port.in.RbacUseCase;
import com.empresarial.auth.domain.model.Rol;
import com.empresarial.auth.infrastructure.entrypoints.reactiveweb.dto.RbacDtos.CreateRequest;
import com.empresarial.auth.infrastructure.entrypoints.reactiveweb.dto.RbacDtos.RoleResponse;
import com.empresarial.auth.infrastructure.entrypoints.reactiveweb.dto.RbacDtos.UpdateRequest;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

@RestController @Validated @RequestMapping("/api/roles")
public class RolesController {
    private final RbacUseCase rbac;
    public RolesController(RbacUseCase rbac) { this.rbac = rbac; }
    @PostMapping @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority(T(com.empresarial.auth.infrastructure.helpers.security.RbacAuthorities).ROLE_MANAGE)")
    public Mono<RoleResponse> create(@Valid @RequestBody CreateRequest body) { return rbac.createRole(body.code(), body.nombre(), body.descripcion()).map(this::response); }
    @GetMapping @PreAuthorize("hasAuthority(T(com.empresarial.auth.infrastructure.helpers.security.RbacAuthorities).ROLE_READ)")
    public Flux<RoleResponse> list() { return rbac.listRoles().map(this::response); }
    @GetMapping("/{id}") @PreAuthorize("hasAuthority(T(com.empresarial.auth.infrastructure.helpers.security.RbacAuthorities).ROLE_READ)")
    public Mono<RoleResponse> get(@PathVariable Long id) { return rbac.getRole(id).map(this::response); }
    @GetMapping("/code/{code}") @PreAuthorize("hasAuthority(T(com.empresarial.auth.infrastructure.helpers.security.RbacAuthorities).ROLE_READ)")
    public Mono<RoleResponse> getByCode(@PathVariable String code) { return rbac.getRoleByCode(code).map(this::response); }
    @PutMapping("/{id}") @PreAuthorize("hasAuthority(T(com.empresarial.auth.infrastructure.helpers.security.RbacAuthorities).ROLE_MANAGE)")
    public Mono<RoleResponse> update(@PathVariable Long id, @Valid @RequestBody UpdateRequest body) {
        return rbac.updateRole(id, body.nombre(), body.descripcion(), body.activo()).map(this::response);
    }
    @DeleteMapping("/{id}") @PreAuthorize("hasAuthority(T(com.empresarial.auth.infrastructure.helpers.security.RbacAuthorities).ROLE_MANAGE)")
    public Mono<RoleResponse> deactivate(@PathVariable Long id) { return rbac.deactivateRole(id).map(this::response); }
    @PutMapping("/{roleId}/permissions/{permissionId}") @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasAuthority(T(com.empresarial.auth.infrastructure.helpers.security.RbacAuthorities).PERMISSION_MANAGE)")
    public Mono<Void> associatePermission(@PathVariable Long roleId, @PathVariable Long permissionId) { return rbac.associatePermission(roleId, permissionId); }
    @DeleteMapping("/{roleId}/permissions/{permissionId}") @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasAuthority(T(com.empresarial.auth.infrastructure.helpers.security.RbacAuthorities).PERMISSION_MANAGE)")
    public Mono<Void> revokePermission(@PathVariable Long roleId, @PathVariable Long permissionId) { return rbac.revokePermission(roleId, permissionId); }
    @GetMapping("/{roleId}/permissions")
    @PreAuthorize("hasAuthority(T(com.empresarial.auth.infrastructure.helpers.security.RbacAuthorities).PERMISSION_READ)")
    public Flux<com.empresarial.auth.infrastructure.entrypoints.reactiveweb.dto.RbacDtos.PermissionResponse> permissions(@PathVariable Long roleId) {
        return rbac.permissionsForRole(roleId).map(permission -> new com.empresarial.auth.infrastructure.entrypoints.reactiveweb.dto.RbacDtos.PermissionResponse(
                permission.id(), permission.code().value(), permission.nombre(), permission.descripcion(), permission.activo(), permission.createdAt(), permission.updatedAt()));
    }
    private RoleResponse response(Rol role) { return new RoleResponse(role.id(), role.code().value(), role.nombre(), role.descripcion(), role.activo(), role.createdAt(), role.updatedAt()); }
}
