package com.empresarial.auth.infrastructure.entrypoints.reactiveweb.controller;

import java.security.Principal;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.empresarial.auth.application.port.in.DeleteUserUseCase;
import com.empresarial.auth.application.port.in.GetUserUseCase;
import com.empresarial.auth.application.port.in.UpdateUserUseCase;
import com.empresarial.auth.infrastructure.entrypoints.reactiveweb.dto.UpdateUsuarioRequest;
import com.empresarial.auth.infrastructure.entrypoints.reactiveweb.dto.UsuarioResponse;
import com.empresarial.auth.infrastructure.entrypoints.reactiveweb.mapper.UsuarioWebMapper;

import jakarta.validation.Valid;
import reactor.core.publisher.Mono;

@RestController
@RequestMapping("/api/users/me")
public class UsuarioController {
    private final GetUserUseCase getUser;
    private final UpdateUserUseCase updateUser;
    private final DeleteUserUseCase deleteUser;
    private final UsuarioWebMapper mapper;

    public UsuarioController(GetUserUseCase getUser, UpdateUserUseCase updateUser,
            DeleteUserUseCase deleteUser, UsuarioWebMapper mapper) {
        this.getUser = getUser;
        this.updateUser = updateUser;
        this.deleteUser = deleteUser;
        this.mapper = mapper;
    }

    @GetMapping
    public Mono<UsuarioResponse> getCurrentUser(Principal principal) {
        return getUser.execute(Long.parseLong(principal.getName())).map(mapper::toResponse);
    }

    @PutMapping
    public Mono<UsuarioResponse> updateCurrentUser(Principal principal,
            @Valid @RequestBody UpdateUsuarioRequest request) {
        return updateUser.execute(Long.parseLong(principal.getName()), mapper.toUpdateCommand(request))
                .map(mapper::toResponse);
    }

    @DeleteMapping
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public Mono<Void> deleteCurrentUser(Principal principal) {
        return deleteUser.execute(Long.parseLong(principal.getName()));
    }
}
