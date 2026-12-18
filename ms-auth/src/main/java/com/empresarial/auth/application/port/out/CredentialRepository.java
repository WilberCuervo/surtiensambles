package com.empresarial.auth.application.port.out;

import com.empresarial.auth.domain.model.Credential;
import reactor.core.publisher.Mono;

public interface CredentialRepository {
    Mono<Credential> save(Credential credential);
    Mono<Credential> findByUserId(Long userId);
    Mono<Credential> update(Credential credential);

    /** Conditional update prevents overwriting a concurrent DISABLED transition. */
    Mono<Credential> updatePasswordUnlessDisabled(Credential credential);
}
