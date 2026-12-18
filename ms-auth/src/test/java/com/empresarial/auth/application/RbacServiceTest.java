package com.empresarial.auth.application;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import com.empresarial.auth.application.port.out.*;
import com.empresarial.auth.application.service.RbacService;
import com.empresarial.auth.domain.exception.AuthorizationException;
import com.empresarial.auth.domain.model.*;
import com.empresarial.auth.domain.valueobject.AccountStatus;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

class RbacServiceTest {
    private final RolRepository roles = mock(RolRepository.class);
    private final PermissionRepository permissions = mock(PermissionRepository.class);
    private final UsuarioRepository users = mock(UsuarioRepository.class);
    private final UsuarioRolRepository userRoles = mock(UsuarioRolRepository.class);
    private final UserRoleAssignmentRepository assignments = mock(UserRoleAssignmentRepository.class);
    private final RolePermissionRepository rolePermissions = mock(RolePermissionRepository.class);
    private final TransactionRunner transactions = mock(TransactionRunner.class);
    private final Instant now = Instant.parse("2026-01-01T00:00:00Z");
    private RbacService service;

    @BeforeEach void setUp() {
        service = new RbacService(roles, permissions, users, userRoles, assignments, rolePermissions,
                transactions, Clock.fixed(now, ZoneOffset.UTC));
        when(transactions.inTransaction(any())).thenAnswer(invocation -> invocation.getArgument(0));
    }

    @Test void createNormalizesCodeAndPersists() {
        Rol created = Rol.create("USER_READ", "Reader", null, now);
        when(roles.findByCode("USER_READ")).thenReturn(Mono.empty());
        when(roles.save(any())).thenReturn(Mono.just(created));
        StepVerifier.create(service.createRole(" user_read ", "Reader", null))
                .expectNext(created).verifyComplete();
        verify(roles).save(argThat(role -> role.code().value().equals("USER_READ")));
    }

    @Test void duplicateRoleCodeIsRejected() {
        when(roles.findByCode("ROLE_READ")).thenReturn(Mono.just(Rol.create("ROLE_READ", "Reader", null, now)));
        StepVerifier.create(service.createRole("role_read", "Reader", null))
                .expectErrorMatches(error -> error instanceof AuthorizationException
                        && ((AuthorizationException) error).getCode().equals("ROLE_ALREADY_EXISTS"))
                .verify();
        verify(roles, never()).save(any());
    }

    @Test void doesNotAssignRoleToDeletedUser() {
        when(users.findById(9L)).thenReturn(Mono.just(Usuario.reconstitute(9L, "gone", "gone@example.test",
                AccountStatus.DELETED, null, now, now)));
        StepVerifier.create(service.assignRole(9L, 2L)).expectError(AuthorizationException.class).verify();
        verifyNoInteractions(assignments);
    }

    @Test void doesNotAssignRoleToUnknownUser() {
        when(users.findById(99L)).thenReturn(Mono.empty());
        StepVerifier.create(service.assignRole(99L, 2L)).expectError(AuthorizationException.class).verify();
        verifyNoInteractions(roles, assignments);
    }

    @Test void rejectsInactiveRoleAndDuplicateAssignment() {
        when(users.findById(1L)).thenReturn(Mono.just(Usuario.reconstitute(1L, "active", "active@example.test",
                AccountStatus.ACTIVE, null, now, now)));
        when(roles.findById(2L)).thenReturn(Mono.just(new Rol(2L,
                com.empresarial.auth.domain.valueobject.AuthorizationCode.of("TEAM_MEMBER"), "Member", null, false, now, now)));
        StepVerifier.create(service.assignRole(1L, 2L)).expectError(AuthorizationException.class).verify();

        when(roles.findById(2L)).thenReturn(Mono.just(Rol.create("TEAM_MEMBER", "Member", null, now).withId(2L)));
        when(assignments.exists(1L, 2L)).thenReturn(Mono.just(true));
        StepVerifier.create(service.assignRole(1L, 2L)).expectError(AuthorizationException.class).verify();
        verify(assignments, never()).add(anyLong(), anyLong());
    }

    @Test void effectivePermissionsAreUniqueAndExcludeInactiveRoleAndPermission() {
        when(users.findById(1L)).thenReturn(Mono.just(Usuario.reconstitute(1L, "active", "active@example.test",
                AccountStatus.ACTIVE, null, now, now)));
        when(userRoles.findByUsuarioId(1L)).thenReturn(Flux.just(UsuarioRol.builder().usuarioId(1L).rolId(3L).build(),
                UsuarioRol.builder().usuarioId(1L).rolId(4L).build()));
        when(roles.findById(3L)).thenReturn(Mono.just(Rol.create("READER", "Reader", null, now).withId(3L)));
        when(roles.findById(4L)).thenReturn(Mono.just(new Rol(4L,
                com.empresarial.auth.domain.valueobject.AuthorizationCode.of("DISABLED_ROLE"), "Disabled", null, false, now, now)));
        when(rolePermissions.findPermissionIdsByRoleId(3L)).thenReturn(Flux.just(5L, 6L));
        when(permissions.findById(5L)).thenReturn(Mono.just(Permiso.create("USER_READ", "Read users", null, now).withId(5L)));
        when(permissions.findById(6L)).thenReturn(Mono.just(new Permiso(6L,
                com.empresarial.auth.domain.valueobject.AuthorizationCode.of("USER_UPDATE"), "Update users", null, false, now, now)));

        StepVerifier.create(service.effectivePermissions(1L).collectList())
                .assertNext(result -> assertEquals(List.of("USER_READ"), result.stream().map(p -> p.code().value()).toList()))
                .verifyComplete();
    }

    @Test void refusesInactivePermissionsAndDuplicateRolePermissionLinks() {
        when(roles.findById(3L)).thenReturn(Mono.just(Rol.create("READER", "Reader", null, now).withId(3L)));
        when(permissions.findById(5L)).thenReturn(Mono.just(new Permiso(5L,
                com.empresarial.auth.domain.valueobject.AuthorizationCode.of("USER_READ"), "Read users", null, false, now, now)));
        StepVerifier.create(service.associatePermission(3L, 5L)).expectError(AuthorizationException.class).verify();
        verify(rolePermissions, never()).add(anyLong(), anyLong());

        when(permissions.findById(6L)).thenReturn(Mono.just(Permiso.create("USER_READ", "Read users", null, now).withId(6L)));
        when(rolePermissions.exists(3L, 6L)).thenReturn(Mono.just(true));
        StepVerifier.create(service.associatePermission(3L, 6L)).expectError(AuthorizationException.class).verify();
        verify(rolePermissions, never()).add(anyLong(), anyLong());
    }

    @Test void deletedIdentityHasNoEffectivePermissionsAndUnknownIdentityErrors() {
        when(users.findById(9L)).thenReturn(Mono.just(Usuario.reconstitute(9L, "gone", "gone@example.test",
                AccountStatus.DELETED, null, now, now)));
        StepVerifier.create(service.effectivePermissions(9L)).verifyComplete();
        verifyNoInteractions(userRoles);

        when(users.findById(10L)).thenReturn(Mono.empty());
        StepVerifier.create(service.effectivePermissions(10L)).expectError(AuthorizationException.class).verify();
    }
}
