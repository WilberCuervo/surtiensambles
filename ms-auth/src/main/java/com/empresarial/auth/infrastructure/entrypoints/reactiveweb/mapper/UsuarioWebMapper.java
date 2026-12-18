package com.empresarial.auth.infrastructure.entrypoints.reactiveweb.mapper;

import org.springframework.stereotype.Component;

import com.empresarial.auth.application.usecase.identity.RegisterUserCommand;
import com.empresarial.auth.application.usecase.identity.UpdateUserCommand;
import com.empresarial.auth.domain.model.Usuario;
import com.empresarial.auth.infrastructure.entrypoints.reactiveweb.dto.UpdateUsuarioRequest;
import com.empresarial.auth.infrastructure.entrypoints.reactiveweb.dto.UsuarioRequest;
import com.empresarial.auth.infrastructure.entrypoints.reactiveweb.dto.UsuarioResponse;

@Component
public class UsuarioWebMapper {
    public RegisterUserCommand toRegistrationCommand(UsuarioRequest request) {
        return new RegisterUserCommand(request.getUsername(), request.getEmail(), request.getPassword());
    }

    public UpdateUserCommand toUpdateCommand(UpdateUsuarioRequest request) {
        return new UpdateUserCommand(request.getUsername(), request.getEmail());
    }

    public UsuarioResponse toResponse(Usuario user) {
        return UsuarioResponse.builder()
                .id(user.getId())
                .username(user.getUsername())
                .email(user.getEmail())
                .status(user.getStatus().name())
                .emailVerifiedAt(user.getEmailVerifiedAt())
                .createdAt(user.getCreatedAt())
                .updatedAt(user.getUpdatedAt())
                .build();
    }
}
