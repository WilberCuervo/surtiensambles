package com.empresarial.auth.infrastructure.drivenadapters.postgres.adapter;

import org.springframework.stereotype.Repository;

import com.empresarial.auth.application.port.out.CredentialRepository;
import com.empresarial.auth.domain.model.Credential;
import com.empresarial.auth.infrastructure.drivenadapters.postgres.mapper.CredentialDataMapper;
import com.empresarial.auth.infrastructure.drivenadapters.postgres.repository.CredentialReactiveRepository;

import reactor.core.publisher.Mono;

@Repository
public class CredentialRepositoryAdapter implements CredentialRepository {
    private final CredentialReactiveRepository repository;
    private final CredentialDataMapper mapper;

    public CredentialRepositoryAdapter(CredentialReactiveRepository repository, CredentialDataMapper mapper) {
        this.repository = repository;
        this.mapper = mapper;
    }

    @Override
    public Mono<Credential> save(Credential credential) {
        return repository.insert(credential.getUserId(), credential.getPasswordHash(),
                        credential.getStatus().name(), credential.getPasswordChangedAt(),
                        credential.getCreatedAt(), credential.getUpdatedAt())
                .thenReturn(credential);
    }

    @Override
    public Mono<Credential> findByUserId(Long userId) {
        return repository.findById(userId).map(mapper::toDomain);
    }

    @Override
    public Mono<Credential> update(Credential credential) {
        return repository.updateCredential(credential.getUserId(), credential.getPasswordHash(),
                        credential.getStatus().name(), credential.getPasswordChangedAt(), credential.getUpdatedAt())
                .flatMap(updated -> updated == 0 ? Mono.empty() : Mono.just(credential));
    }

    @Override
    public Mono<Credential> updatePasswordUnlessDisabled(Credential credential) {
        return repository.updatePasswordUnlessDisabled(credential.getUserId(), credential.getPasswordHash(),
                        credential.getPasswordChangedAt(), credential.getUpdatedAt())
                .flatMap(updated -> updated == 0 ? Mono.empty() : Mono.just(credential));
    }
}
