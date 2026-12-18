package com.empresarial.auth.infrastructure.entrypoints.reactiveweb.controller;

import org.springframework.http.HttpStatus;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.DeleteMapping;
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
import com.empresarial.auth.domain.model.Permiso;
import com.empresarial.auth.infrastructure.entrypoints.reactiveweb.dto.RbacDtos.CreateRequest;
import com.empresarial.auth.infrastructure.entrypoints.reactiveweb.dto.RbacDtos.PermissionResponse;
import com.empresarial.auth.infrastructure.entrypoints.reactiveweb.dto.RbacDtos.UpdateRequest;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

@RestController @Validated @RequestMapping("/api/permissions")
public class PermissionsController {
    private final RbacUseCase rbac;
    public PermissionsController(RbacUseCase rbac) { this.rbac = rbac; }
    @PostMapping @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority(T(com.empresarial.auth.infrastructure.helpers.security.RbacAuthorities).PERMISSION_MANAGE)")
    public Mono<PermissionResponse> create(@Valid @RequestBody CreateRequest body) { return rbac.createPermission(body.code(), body.nombre(), body.descripcion()).map(this::response); }
    @GetMapping @PreAuthorize("hasAuthority(T(com.empresarial.auth.infrastructure.helpers.security.RbacAuthorities).PERMISSION_READ)")
    public Flux<PermissionResponse> list() { return rbac.listPermissions().map(this::response); }
    @GetMapping("/{id}") @PreAuthorize("hasAuthority(T(com.empresarial.auth.infrastructure.helpers.security.RbacAuthorities).PERMISSION_READ)")
    public Mono<PermissionResponse> get(@PathVariable Long id) { return rbac.getPermission(id).map(this::response); }
    @GetMapping("/code/{code}") @PreAuthorize("hasAuthority(T(com.empresarial.auth.infrastructure.helpers.security.RbacAuthorities).PERMISSION_READ)")
    public Mono<PermissionResponse> getByCode(@PathVariable String code) { return rbac.getPermissionByCode(code).map(this::response); }
    @PutMapping("/{id}") @PreAuthorize("hasAuthority(T(com.empresarial.auth.infrastructure.helpers.security.RbacAuthorities).PERMISSION_MANAGE)")
    public Mono<PermissionResponse> update(@PathVariable Long id, @Valid @RequestBody UpdateRequest body) {
        return rbac.updatePermission(id, body.nombre(), body.descripcion(), body.activo()).map(this::response);
    }
    @DeleteMapping("/{id}") @PreAuthorize("hasAuthority(T(com.empresarial.auth.infrastructure.helpers.security.RbacAuthorities).PERMISSION_MANAGE)")
    public Mono<PermissionResponse> deactivate(@PathVariable Long id) { return rbac.deactivatePermission(id).map(this::response); }
    private PermissionResponse response(Permiso permission) { return new PermissionResponse(permission.id(), permission.code().value(), permission.nombre(), permission.descripcion(), permission.activo(), permission.createdAt(), permission.updatedAt()); }
}
