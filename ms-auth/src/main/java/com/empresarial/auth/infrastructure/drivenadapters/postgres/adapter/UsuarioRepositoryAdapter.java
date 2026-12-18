package com.empresarial.auth.infrastructure.drivenadapters.postgres.adapter;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Repository;

import com.empresarial.auth.application.port.out.UsuarioRepository;
import com.empresarial.auth.domain.exception.DuplicateIdentityException;
import com.empresarial.auth.domain.model.Usuario;
import com.empresarial.auth.infrastructure.drivenadapters.postgres.mapper.UsuarioDataMapper;
import com.empresarial.auth.infrastructure.drivenadapters.postgres.repository.UsuarioReactiveRepository;

import reactor.core.publisher.Mono;

@Repository
public class UsuarioRepositoryAdapter implements UsuarioRepository {
    private final UsuarioReactiveRepository repository;
    private final UsuarioDataMapper mapper;

    public UsuarioRepositoryAdapter(UsuarioReactiveRepository repository, UsuarioDataMapper mapper) {
        this.repository = repository;
        this.mapper = mapper;
    }

    @Override
    public Mono<Usuario> save(Usuario usuario) {
        return repository.save(mapper.toEntity(usuario))
                .map(mapper::toDomain)
                .onErrorMap(DataIntegrityViolationException.class, error -> new DuplicateIdentityException());
    }

    @Override
    public Mono<Usuario> update(Usuario usuario) {
        if (usuario.getId() == null) {
            return Mono.error(new IllegalArgumentException("user id is required"));
        }
        return repository.updateIdentity(usuario.getId(), usuario.getUsername(), usuario.getEmail(),
                        usuario.getStatus().name(), usuario.getEmailVerifiedAt(), usuario.getUpdatedAt())
                .flatMap(updated -> updated == 0 ? Mono.empty() : Mono.just(usuario))
                .onErrorMap(DataIntegrityViolationException.class, error -> new DuplicateIdentityException());
    }

    @Override
    public Mono<Usuario> findById(Long id) {
        return repository.findById(id).map(mapper::toDomain);
    }

    @Override
    public Mono<Usuario> findByUsername(String username) {
        return repository.findByUsername(username).map(mapper::toDomain);
    }

    @Override
    public Mono<Usuario> findByEmail(String email) {
        return repository.findByEmail(email).map(mapper::toDomain);
    }

    @Override
    public Mono<Boolean> existsByUsername(String username) {
        return repository.existsByUsername(username);
    }

    @Override
    public Mono<Boolean> existsByEmail(String email) {
        return repository.existsByEmail(email);
    }

    @Override
    public Mono<Boolean> existsByUsernameAndIdNot(String username, Long id) {
        return repository.existsByUsernameAndIdNot(username, id);
    }

    @Override
    public Mono<Boolean> existsByEmailAndIdNot(String email, Long id) {
        return repository.existsByEmailAndIdNot(email, id);
    }
}
