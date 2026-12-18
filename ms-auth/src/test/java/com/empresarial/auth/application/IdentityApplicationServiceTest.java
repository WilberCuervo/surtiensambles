package com.empresarial.auth.application;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.empresarial.auth.application.port.out.CredentialRepository;
import com.empresarial.auth.application.port.out.PasswordHasher;
import com.empresarial.auth.application.port.out.TransactionRunner;
import com.empresarial.auth.application.port.out.UsuarioRepository;
import com.empresarial.auth.application.service.DeleteUserService;
import com.empresarial.auth.application.service.GetUserService;
import com.empresarial.auth.application.service.RegisterUserService;
import com.empresarial.auth.application.service.UpdateUserService;
import com.empresarial.auth.application.usecase.identity.RegisterUserCommand;
import com.empresarial.auth.application.usecase.identity.UpdateUserCommand;
import com.empresarial.auth.domain.exception.DuplicateIdentityException;
import com.empresarial.auth.domain.exception.IdentityNotFoundException;
import com.empresarial.auth.domain.model.Credential;
import com.empresarial.auth.domain.model.Usuario;
import com.empresarial.auth.domain.valueobject.AccountStatus;

import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

@ExtendWith(MockitoExtension.class)
class IdentityApplicationServiceTest {
    private static final Instant NOW = Instant.parse("2026-01-02T03:04:05Z");
    private static final Clock CLOCK = Clock.fixed(NOW, ZoneOffset.UTC);

    @Mock private UsuarioRepository users;
    @Mock private CredentialRepository credentials;
    @Mock private PasswordHasher passwordHasher;
    @Mock private TransactionRunner transactionRunner;

    private RegisterUserService register;

    @BeforeEach
    void setUp() {
        register = new RegisterUserService(users, credentials, passwordHasher, transactionRunner, CLOCK);
    }

    @Test
    void registersUserAndCredentialAtomicallyUsingPasswordHasher() {
        passThroughTransactions();
        Usuario persisted = Usuario.register("sample", "sample@example.com", NOW).withId(17L);
        when(users.existsByUsername("sample")).thenReturn(Mono.just(false));
        when(users.existsByEmail("sample@example.com")).thenReturn(Mono.just(false));
        when(users.save(any(Usuario.class))).thenReturn(Mono.just(persisted));
        when(passwordHasher.hash("raw-password")).thenReturn("bcrypt-hash");
        when(credentials.save(any(Credential.class))).thenAnswer(invocation -> Mono.just(invocation.getArgument(0)));

        StepVerifier.create(register.execute(new RegisterUserCommand(
                        " Sample ", " SAMPLE@EXAMPLE.COM ", "raw-password")))
                .expectNextMatches(user -> user.getId().equals(17L)
                        && user.getUsername().equals("sample")
                        && user.getStatus() == AccountStatus.PENDING_VERIFICATION)
                .verifyComplete();

        verify(passwordHasher).hash("raw-password");
        verify(credentials).save(argThat(credential -> credential.getUserId().equals(17L)
                && credential.getPasswordHash().equals("bcrypt-hash")));
    }

    @Test
    void rejectsDuplicateUsernameBeforeHashingPassword() {
        passThroughTransactions();
        when(users.existsByUsername("sample")).thenReturn(Mono.just(true));

        StepVerifier.create(register.execute(new RegisterUserCommand("sample", "sample@example.com", "secret")))
                .expectError(DuplicateIdentityException.class)
                .verify();

        verify(users, never()).save(any());
        verify(passwordHasher, never()).hash(any());
    }

    @Test
    void rejectsDuplicateEmailBeforeHashingPassword() {
        passThroughTransactions();
        when(users.existsByUsername("sample")).thenReturn(Mono.just(false));
        when(users.existsByEmail("sample@example.com")).thenReturn(Mono.just(true));

        StepVerifier.create(register.execute(new RegisterUserCommand("sample", "sample@example.com", "secret")))
                .expectError(DuplicateIdentityException.class)
                .verify();

        verify(users, never()).save(any());
        verify(passwordHasher, never()).hash(any());
    }

    @Test
    void getsOnlyTheAuthenticatedUsersIdentityAndReportsMissingIdentity() {
        when(users.findById(17L)).thenReturn(Mono.empty());

        StepVerifier.create(new GetUserService(users).execute(17L))
                .expectError(IdentityNotFoundException.class)
                .verify();
    }

    @Test
    void updatesIdentityAndKeepsCredentialOutsideTheUser() {
        passThroughTransactions();
        Usuario current = Usuario.register("sample", "sample@example.com", NOW).withId(17L);
        when(users.findById(17L)).thenReturn(Mono.just(current));
        when(users.existsByUsernameAndIdNot("renamed", 17L)).thenReturn(Mono.just(false));
        when(users.existsByEmailAndIdNot("new@example.com", 17L)).thenReturn(Mono.just(false));
        when(users.update(any(Usuario.class))).thenAnswer(invocation -> Mono.just(invocation.getArgument(0)));

        StepVerifier.create(new UpdateUserService(users, transactionRunner, CLOCK).execute(
                        17L, new UpdateUserCommand(" Renamed ", " NEW@example.com ")))
                .expectNextMatches(user -> user.getUsername().equals("renamed")
                        && user.getEmail().equals("new@example.com")
                        && user.getEmailVerifiedAt() == null)
                .verifyComplete();
    }

    @Test
    void logicallyDeletesTheAuthenticatedIdentity() {
        passThroughTransactions();
        Usuario current = Usuario.register("sample", "sample@example.com", NOW).withId(17L);
        when(users.findById(17L)).thenReturn(Mono.just(current));
        when(users.update(any(Usuario.class))).thenAnswer(invocation -> Mono.just(invocation.getArgument(0)));

        StepVerifier.create(new DeleteUserService(users, transactionRunner, CLOCK).execute(17L))
                .verifyComplete();

        verify(users).update(argThat(user -> user.getStatus() == AccountStatus.DELETED));
    }

    @Test
    void reportsMissingUserDuringUpdate() {
        passThroughTransactions();
        when(users.findById(88L)).thenReturn(Mono.empty());

        StepVerifier.create(new UpdateUserService(users, transactionRunner, CLOCK).execute(
                        88L, new UpdateUserCommand("new", "new@example.com")))
                .expectError(IdentityNotFoundException.class)
                .verify();
    }

    @Test
    void reportsMissingUserDuringDelete() {
        passThroughTransactions();
        when(users.findById(88L)).thenReturn(Mono.empty());

        StepVerifier.create(new DeleteUserService(users, transactionRunner, CLOCK).execute(88L))
                .expectError(IdentityNotFoundException.class)
                .verify();
    }

    private void passThroughTransactions() {
        when(transactionRunner.inTransaction(any())).thenAnswer(invocation -> invocation.getArgument(0));
    }
}
