package com.empresarial.auth.infrastructure.configuration;

import java.time.Clock;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.transaction.ReactiveTransactionManager;
import org.springframework.transaction.reactive.TransactionalOperator;

import com.empresarial.auth.application.port.in.DeleteUserUseCase;
import com.empresarial.auth.application.port.in.AuthenticateUserUseCase;
import com.empresarial.auth.application.port.in.EffectivePermissionsUseCase;
import com.empresarial.auth.application.port.in.GetUserUseCase;
import com.empresarial.auth.application.port.in.RegisterUserUseCase;
import com.empresarial.auth.application.port.in.UpdateUserUseCase;
import com.empresarial.auth.application.port.in.SessionUseCase;
import com.empresarial.auth.application.port.in.ChangePasswordUseCase;
import com.empresarial.auth.application.port.in.PasswordRecoveryUseCase;
import com.empresarial.auth.application.port.out.CredentialRepository;
import com.empresarial.auth.application.port.out.AccessTokenIssuer;
import com.empresarial.auth.application.port.out.PasswordHasher;
import com.empresarial.auth.application.port.out.PermissionRepository;
import com.empresarial.auth.application.port.out.RolRepository;
import com.empresarial.auth.application.port.out.RolePermissionRepository;
import com.empresarial.auth.application.port.out.TransactionRunner;
import com.empresarial.auth.application.port.out.UsuarioRepository;
import com.empresarial.auth.application.port.out.UsuarioRolRepository;
import com.empresarial.auth.application.port.out.SessionRepository;
import com.empresarial.auth.application.port.out.RefreshTokenRepository;
import com.empresarial.auth.application.port.out.RefreshTokenCrypto;
import com.empresarial.auth.application.port.out.PasswordResetTokenRepository;
import com.empresarial.auth.application.port.out.PasswordResetNotificationPort;
import com.empresarial.auth.application.port.out.UserRoleAssignmentRepository;
import com.empresarial.auth.application.port.out.EmailVerificationRepository;
import com.empresarial.auth.application.port.out.NotificationPort;
import com.empresarial.auth.application.port.out.AuditPort;
import com.empresarial.auth.application.port.out.RefreshTokenCrypto;
import com.empresarial.auth.application.usecase.auth.VerifyEmailUseCase;
import com.empresarial.auth.application.service.DeleteUserService;
import com.empresarial.auth.application.service.GetUserService;
import com.empresarial.auth.application.service.RegisterUserService;
import com.empresarial.auth.application.service.UpdateUserService;
import com.empresarial.auth.application.usecase.auth.LoginUseCase;
import com.empresarial.auth.application.port.in.RbacUseCase;
import com.empresarial.auth.application.service.RbacService;
import com.empresarial.auth.application.service.SessionService;
import com.empresarial.auth.application.usecase.password.CambiarPasswordUseCase;
import com.empresarial.auth.application.usecase.password.RecuperarPasswordUseCase;
import com.empresarial.auth.infrastructure.helpers.security.SessionProperties;

@Configuration
public class UseCaseConfig {
    @Bean
    Clock applicationClock() {
        return Clock.systemUTC();
    }

    @Bean
    TransactionalOperator transactionalOperator(ReactiveTransactionManager transactionManager) {
        return TransactionalOperator.create(transactionManager);
    }

    @Bean
    RegisterUserUseCase registerUserUseCase(UsuarioRepository users, CredentialRepository credentials,
            PasswordHasher passwordHasher, TransactionRunner transactionRunner, Clock clock) {
        return new RegisterUserService(users, credentials, passwordHasher, transactionRunner, clock);
    }

    @Bean
    GetUserUseCase getUserUseCase(UsuarioRepository users) {
        return new GetUserService(users);
    }

    @Bean
    UpdateUserUseCase updateUserUseCase(UsuarioRepository users, TransactionRunner transactionRunner, Clock clock) {
        return new UpdateUserService(users, transactionRunner, clock);
    }

    @Bean
    DeleteUserUseCase deleteUserUseCase(UsuarioRepository users, TransactionRunner transactionRunner, Clock clock) {
        return new DeleteUserService(users, transactionRunner, clock);
    }

    @Bean
    RbacUseCase rbacUseCase(RolRepository roles, PermissionRepository permissions, UsuarioRepository users,
            UsuarioRolRepository userRoles, UserRoleAssignmentRepository assignments,
            RolePermissionRepository rolePermissions, TransactionRunner transactions, Clock clock) {
        return new RbacService(roles, permissions, users, userRoles, assignments, rolePermissions, transactions, clock);
    }

    @Bean
    AuthenticateUserUseCase authenticateUserUseCase(UsuarioRepository users, CredentialRepository credentials,
            PasswordHasher passwordHasher, EffectivePermissionsUseCase effectivePermissions,
            SessionUseCase sessions, com.empresarial.auth.application.service.MfaService mfa,
            com.empresarial.auth.application.service.AccountProtectionService protection,
            org.springframework.core.env.Environment env) {
        return new LoginUseCase(users, credentials, passwordHasher, effectivePermissions, sessions, mfa,
                env.getProperty("auth.mfa.enabled", Boolean.class, false), protection);
    }

    @Bean
    com.empresarial.auth.application.service.AccountProtectionService accountProtectionService(
            com.empresarial.auth.application.port.out.AccountProtectionRepository repository, AuditPort audit,
            Clock clock, org.springframework.core.env.Environment env) {
        return new com.empresarial.auth.application.service.AccountProtectionService(repository, audit, clock,
                env.getProperty("auth.account-protection.max-failed-attempts", Integer.class, 5),
                java.time.Duration.ofSeconds(env.getProperty("auth.account-protection.lock-duration-seconds", Long.class, 900L)));
    }

    @Bean
    com.empresarial.auth.application.service.MfaService mfaService(
            com.empresarial.auth.application.port.out.MfaChallengeRepository challenges,
            UsuarioRepository users, CredentialRepository credentials, NotificationPort notifications,
            AuditPort audit, EffectivePermissionsUseCase permissions, SessionUseCase sessions, Clock clock,
            com.empresarial.auth.application.service.AccountProtectionService protection,
            org.springframework.core.env.Environment env) {
        boolean enabled=env.getProperty("auth.mfa.enabled",Boolean.class,false);
        String pepper=env.getProperty("auth.mfa.otp-pepper", "");
        if (enabled && pepper.length()<32) throw new IllegalStateException("OTP_PEPPER must contain at least 32 characters when MFA is enabled");
        if (pepper.length()<32) {
            byte[] ephemeral=new byte[48]; new java.security.SecureRandom().nextBytes(ephemeral);
            pepper=java.util.Base64.getEncoder().encodeToString(ephemeral);
        }
        return new com.empresarial.auth.application.service.MfaService(challenges,users,credentials,notifications,
                audit,permissions,sessions,clock,
                java.time.Duration.ofSeconds(env.getProperty("auth.mfa.otp-ttl-seconds",Long.class,300L)),
                env.getProperty("auth.mfa.max-attempts",Integer.class,5),
                env.getProperty("auth.mfa.max-resends",Integer.class,3),pepper,protection);
    }

    @Bean
    SessionUseCase sessionUseCase(SessionRepository sessions, RefreshTokenRepository refreshTokens,
            RefreshTokenCrypto tokenCrypto, TransactionRunner transactions, UsuarioRepository users,
            CredentialRepository credentials, EffectivePermissionsUseCase permissions,
            AccessTokenIssuer accessTokens, Clock clock, SessionProperties properties) {
        return new SessionService(sessions, refreshTokens, tokenCrypto, transactions, users, credentials,
                permissions, accessTokens, clock, properties.absoluteTtlDays(), properties.refreshTokenTtlDays());
    }

    @Bean
    ChangePasswordUseCase changePasswordUseCase(UsuarioRepository users, CredentialRepository credentials,
            PasswordHasher hasher, SessionUseCase sessions, TransactionRunner transactions, Clock clock) {
        return new CambiarPasswordUseCase(users, credentials, hasher, sessions, transactions, clock);
    }

    @Bean
    PasswordRecoveryUseCase passwordRecoveryUseCase(UsuarioRepository users, CredentialRepository credentials,
            PasswordResetTokenRepository resetTokens, RefreshTokenCrypto tokenCrypto,
            PasswordResetNotificationPort notifications, PasswordHasher hasher, SessionUseCase sessions,
            TransactionRunner transactions, Clock clock) {
        return new RecuperarPasswordUseCase(users, credentials, resetTokens, tokenCrypto, notifications,
                hasher, sessions, transactions, clock);
    }

    @Bean
    VerifyEmailUseCase verifyEmailUseCase(UsuarioRepository users, EmailVerificationRepository tokens,
            RefreshTokenCrypto tokenCrypto, NotificationPort notifications, AuditPort audit,
            TransactionRunner transactions, Clock clock,
            org.springframework.core.env.Environment env) {
        long ttl = env.getProperty("auth.email-verification-ttl-seconds", Long.class, 86400L);
        return new VerifyEmailUseCase(users, tokens, tokenCrypto, notifications, audit, transactions, clock,
                java.time.Duration.ofSeconds(Math.max(60, ttl)));
    }
}
