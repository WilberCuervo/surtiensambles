package com.empresarial.auth.application.service;

import java.time.Clock;

import com.empresarial.auth.application.port.in.DeleteUserUseCase;
import com.empresarial.auth.application.port.out.TransactionRunner;
import com.empresarial.auth.application.port.out.UsuarioRepository;
import com.empresarial.auth.domain.exception.IdentityNotFoundException;

import reactor.core.publisher.Mono;

public final class DeleteUserService implements DeleteUserUseCase {
    private final UsuarioRepository users;
    private final TransactionRunner transactionRunner;
    private final Clock clock;

    public DeleteUserService(UsuarioRepository users, TransactionRunner transactionRunner, Clock clock) {
        this.users = users;
        this.transactionRunner = transactionRunner;
        this.clock = clock;
    }

    @Override
    public Mono<Void> execute(Long authenticatedUserId) {
        return Mono.defer(() -> transactionRunner.inTransaction(
                users.findById(authenticatedUserId)
                        .filter(user -> user.getStatus() != com.empresarial.auth.domain.valueobject.AccountStatus.DELETED)
                        .switchIfEmpty(Mono.error(new IdentityNotFoundException()))
                        .flatMap(user -> users.update(user.markDeleted(clock.instant())))
                        .then()));
    }
}
