package com.empresarial.auth.application.service;

import java.time.Clock;
import java.time.Instant;

import com.empresarial.auth.application.port.in.RegisterUserUseCase;
import com.empresarial.auth.application.port.out.CredentialRepository;
import com.empresarial.auth.application.port.out.PasswordHasher;
import com.empresarial.auth.application.port.out.TransactionRunner;
import com.empresarial.auth.application.port.out.UsuarioRepository;
import com.empresarial.auth.application.usecase.identity.RegisterUserCommand;
import com.empresarial.auth.domain.exception.DuplicateIdentityException;
import com.empresarial.auth.domain.exception.InvalidIdentityInputException;
import com.empresarial.auth.domain.model.Credential;
import com.empresarial.auth.domain.model.Usuario;
import com.empresarial.auth.domain.valueobject.EmailAddress;
import com.empresarial.auth.domain.valueobject.Username;

import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

public final class RegisterUserService implements RegisterUserUseCase {
    private final UsuarioRepository users;
    private final CredentialRepository credentials;
    private final PasswordHasher passwordHasher;
    private final TransactionRunner transactionRunner;
    private final Clock clock;

    public RegisterUserService(UsuarioRepository users, CredentialRepository credentials,
            PasswordHasher passwordHasher, TransactionRunner transactionRunner, Clock clock) {
        this.users = users;
        this.credentials = credentials;
        this.passwordHasher = passwordHasher;
        this.transactionRunner = transactionRunner;
        this.clock = clock;
    }

    @Override
    public Mono<Usuario> execute(RegisterUserCommand command) {
        return Mono.defer(() -> {
            Username username;
            EmailAddress email;
            try {
                if (command == null || command.rawPassword() == null || command.rawPassword().isBlank()) {
                    throw new IllegalArgumentException();
                }
                username = Username.of(command.username());
                email = EmailAddress.of(command.email());
            } catch (RuntimeException invalidInput) {
                return Mono.error(new InvalidIdentityInputException());
            }
            return transactionRunner.inTransaction(
                    users.existsByUsername(username.value())
                            .flatMap(usernameExists -> usernameExists
                                    ? Mono.error(new DuplicateIdentityException())
                                    : users.existsByEmail(email.value()))
                            .flatMap(emailExists -> emailExists
                                    ? Mono.error(new DuplicateIdentityException())
                                    : persistIdentity(username, email, command.rawPassword())));
        });
    }

    private Mono<Usuario> persistIdentity(Username username, EmailAddress email, String rawPassword) {
        Instant now = clock.instant();
        Usuario user = Usuario.register(username.value(), email.value(), now);
        return users.save(user)
                .flatMap(savedUser -> Mono.fromCallable(() -> passwordHasher.hash(rawPassword))
                        .subscribeOn(Schedulers.boundedElastic())
                        .flatMap(passwordHash -> credentials.save(Credential.create(savedUser.getId(), passwordHash, now)))
                        .thenReturn(savedUser));
    }
}
