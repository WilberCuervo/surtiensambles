package com.empresarial.auth.application.service;

import java.time.Clock;

import com.empresarial.auth.application.port.in.UpdateUserUseCase;
import com.empresarial.auth.application.port.out.TransactionRunner;
import com.empresarial.auth.application.port.out.UsuarioRepository;
import com.empresarial.auth.application.usecase.identity.UpdateUserCommand;
import com.empresarial.auth.domain.exception.DuplicateIdentityException;
import com.empresarial.auth.domain.exception.IdentityNotFoundException;
import com.empresarial.auth.domain.exception.InvalidIdentityInputException;
import com.empresarial.auth.domain.model.Usuario;
import com.empresarial.auth.domain.valueobject.EmailAddress;
import com.empresarial.auth.domain.valueobject.Username;

import reactor.core.publisher.Mono;

public final class UpdateUserService implements UpdateUserUseCase {
    private final UsuarioRepository users;
    private final TransactionRunner transactionRunner;
    private final Clock clock;

    public UpdateUserService(UsuarioRepository users, TransactionRunner transactionRunner, Clock clock) {
        this.users = users;
        this.transactionRunner = transactionRunner;
        this.clock = clock;
    }

    @Override
    public Mono<Usuario> execute(Long authenticatedUserId, UpdateUserCommand command) {
        return Mono.defer(() -> {
            Username updatedUsername;
            EmailAddress updatedEmail;
            try {
                if (authenticatedUserId == null || authenticatedUserId < 1) throw new IllegalArgumentException();
                if (command == null) {
                    throw new IllegalArgumentException();
                }
                updatedUsername = Username.of(command.username());
                updatedEmail = EmailAddress.of(command.email());
            } catch (RuntimeException invalidInput) {
                return Mono.error(new InvalidIdentityInputException());
            }
            return transactionRunner.inTransaction(users.findById(authenticatedUserId)
                    .filter(user -> user.getStatus() != com.empresarial.auth.domain.valueobject.AccountStatus.DELETED)
                    .switchIfEmpty(Mono.error(new IdentityNotFoundException()))
                    .flatMap(user -> validateUniqueIdentity(updatedUsername.value(), updatedEmail.value(), user.getId())
                            .then(users.update(user.updateIdentity(
                                    updatedUsername.value(), updatedEmail.value(), clock.instant())))));
        });
    }

    private Mono<Void> validateUniqueIdentity(String username, String email, Long userId) {
        return users.existsByUsernameAndIdNot(username, userId)
                .flatMap(usernameExists -> usernameExists
                        ? Mono.error(new DuplicateIdentityException())
                        : users.existsByEmailAndIdNot(email, userId))
                .flatMap(emailExists -> emailExists
                        ? Mono.error(new DuplicateIdentityException())
                        : Mono.empty());
    }
}
