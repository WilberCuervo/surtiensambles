package com.empresarial.auth.application;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import com.empresarial.auth.application.model.SessionTokenResult;
import com.empresarial.auth.application.port.in.EffectivePermissionsUseCase;
import com.empresarial.auth.application.port.in.SessionUseCase;
import com.empresarial.auth.application.port.out.*;
import com.empresarial.auth.application.service.MfaService;
import com.empresarial.auth.application.service.AccountProtectionService;
import com.empresarial.auth.domain.exception.InvalidCredentialsException;
import com.empresarial.auth.domain.model.*;
import com.empresarial.auth.domain.valueobject.*;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

@ExtendWith(MockitoExtension.class)
class MfaServiceTest {
    private static final Instant NOW=Instant.parse("2026-01-02T03:04:05Z");
    private static final Clock CLOCK=Clock.fixed(NOW,ZoneOffset.UTC);
    @Mock MfaChallengeRepository challenges; @Mock UsuarioRepository users; @Mock CredentialRepository credentials;
    @Mock NotificationPort notifications; @Mock AuditPort audit; @Mock EffectivePermissionsUseCase permissions;
    @Mock SessionUseCase sessions;
    private MfaService service;
    @BeforeEach void setup() { service=new MfaService(challenges,users,credentials,notifications,audit,permissions,sessions,CLOCK,Duration.ofMinutes(5),5,3,"0123456789abcdef0123456789abcdef"); }

    @Test void validOtpRechecksIdentityAndIssuesSessionOnlyAfterConsumption() {
        UUID id=UUID.randomUUID();
        when(challenges.consumeValid(eq(id),anyString(),eq(NOW),eq(5))).thenReturn(Mono.just(17L));
        when(audit.record(anyString(),eq(17L))).thenReturn(Mono.empty());
        when(users.findById(17L)).thenReturn(Mono.just(Usuario.reconstitute(17L,"user","u@example.test",AccountStatus.ACTIVE,NOW,NOW,NOW)));
        when(credentials.findByUserId(17L)).thenReturn(Mono.just(Credential.reconstitute(17L,"bcrypt",CredentialStatus.ACTIVE,NOW,NOW,NOW)));
        when(permissions.effectivePermissions(17L)).thenReturn(Flux.empty());
        UUID sessionId=UUID.randomUUID();
        when(sessions.createForLogin(17L,java.util.List.of())).thenReturn(Mono.just(new SessionTokenResult("access",NOW.plusSeconds(60),60,"refresh",NOW.plusSeconds(3600),sessionId)));
        StepVerifier.create(service.verify(id,"123456")).assertNext(result -> {
            assertEquals("access",result.accessToken()); assertEquals(sessionId,result.sessionId());
        }).verifyComplete();
        verify(challenges).consumeValid(eq(id),anyString(),eq(NOW),eq(5));
        verify(sessions).createForLogin(17L,java.util.List.of());
    }

    @Test void invalidOtpIsRejectedAndCountsAttemptWithoutCreatingSession() {
        UUID id=UUID.randomUUID();
        when(challenges.consumeValid(eq(id),anyString(),eq(NOW),eq(5))).thenReturn(Mono.empty());
        when(challenges.registerFailure(id,NOW,5)).thenReturn(Mono.just(1));
        when(audit.record("MFA_INVALID",null)).thenReturn(Mono.empty());
        StepVerifier.create(service.verify(id,"000000")).expectError(InvalidCredentialsException.class).verify();
        verify(sessions,never()).createForLogin(anyLong(),anyList());
    }

    @Test void malformedOtpDoesNotReachRepository() {
        StepVerifier.create(service.verify(UUID.randomUUID(),"12x")).expectError(InvalidCredentialsException.class).verify();
        verifyNoInteractions(challenges);
    }

    @Test void accountLockPreventsMfaChallengeConsumption() {
        AccountProtectionRepository state=org.mockito.Mockito.mock(AccountProtectionRepository.class);
        when(state.isLocked(17L,NOW)).thenReturn(Mono.just(true));
        AccountProtectionService protection=new AccountProtectionService(state,audit,CLOCK,5,Duration.ofMinutes(15));
        service=new MfaService(challenges,users,credentials,notifications,audit,permissions,sessions,CLOCK,
                Duration.ofMinutes(5),5,3,"0123456789abcdef0123456789abcdef",protection);
        UUID id=UUID.randomUUID();
        when(challenges.findActiveUserId(id,NOW)).thenReturn(Mono.just(17L));
        StepVerifier.create(service.verify(id,"123456")).expectError(InvalidCredentialsException.class).verify();
        verify(challenges,never()).consumeValid(eq(id),anyString(),eq(NOW),eq(5));
    }

    @Test void exhaustedAttemptsAreBlockedAndAudited() {
        UUID id=UUID.randomUUID();
        when(challenges.consumeValid(eq(id),anyString(),eq(NOW),eq(5))).thenReturn(Mono.empty());
        when(challenges.registerFailure(id,NOW,5)).thenReturn(Mono.just(5));
        when(audit.record("MFA_BLOCKED",null)).thenReturn(Mono.empty());
        StepVerifier.create(service.verify(id,"123456")).expectError(InvalidCredentialsException.class).verify();
        verify(challenges).registerFailure(id,NOW,5);
        verify(audit).record("MFA_BLOCKED",null);
        verifyNoInteractions(sessions);
    }

    @Test void resendSendsNewCodeOnlyWhenRepositoryAtomicallyReservesCapacity() {
        UUID id=UUID.randomUUID();
        when(challenges.findActiveUserId(id,NOW)).thenReturn(Mono.just(17L));
        when(users.findById(17L)).thenReturn(Mono.just(Usuario.reconstitute(17L,"user","u@example.test",AccountStatus.ACTIVE,NOW,NOW,NOW)));
        when(credentials.findByUserId(17L)).thenReturn(Mono.just(Credential.reconstitute(17L,"bcrypt",CredentialStatus.ACTIVE,NOW,NOW,NOW)));
        when(challenges.reserveResend(eq(id),anyString(),eq(NOW),eq(NOW.plusSeconds(300)),eq(3))).thenReturn(Mono.just(true));
        when(notifications.sendOtp(eq("u@example.test"),anyString())).thenReturn(Mono.empty());
        when(audit.record("MFA_OTP_RESENT",17L)).thenReturn(Mono.empty());
        StepVerifier.create(service.resend(id)).verifyComplete();
        verify(notifications).sendOtp(eq("u@example.test"),argThat(code->code.matches("[0-9]{6}")));
    }

    @Test void failedChallengePersistenceDoesNotSendOtpOrAuditSuccess() {
        when(users.findById(17L)).thenReturn(Mono.just(Usuario.reconstitute(17L,"user","u@example.test",AccountStatus.ACTIVE,NOW,NOW,NOW)));
        when(challenges.create(any(UUID.class),eq(17L),anyString(),eq(NOW),eq(NOW.plusSeconds(300))))
                .thenReturn(Mono.error(new IllegalStateException("storage unavailable")));
        when(audit.record("MFA_DELIVERY_FAILED",17L)).thenReturn(Mono.empty());
        StepVerifier.create(service.start(17L)).expectError(IllegalStateException.class).verify();
        verifyNoInteractions(notifications);
        verify(audit,never()).record("MFA_REQUESTED",17L);
    }

    @Test void failedResendIsAuditedWithoutRecordingSuccess() {
        UUID id=UUID.randomUUID();
        when(challenges.findActiveUserId(id,NOW)).thenReturn(Mono.just(17L));
        when(users.findById(17L)).thenReturn(Mono.just(Usuario.reconstitute(17L,"user","u@example.test",AccountStatus.ACTIVE,NOW,NOW,NOW)));
        when(credentials.findByUserId(17L)).thenReturn(Mono.just(Credential.reconstitute(17L,"bcrypt",CredentialStatus.ACTIVE,NOW,NOW,NOW)));
        when(challenges.reserveResend(eq(id),anyString(),eq(NOW),eq(NOW.plusSeconds(300)),eq(3))).thenReturn(Mono.just(true));
        when(notifications.sendOtp(eq("u@example.test"),anyString())).thenReturn(Mono.error(new IllegalStateException("provider unavailable")));
        when(audit.record("MFA_DELIVERY_FAILED",17L)).thenReturn(Mono.empty());
        StepVerifier.create(service.resend(id)).expectError(IllegalStateException.class).verify();
        verify(audit,never()).record("MFA_OTP_RESENT",17L);
    }

    @Test void resendLimitDoesNotDeliverAnotherOtp() {
        UUID id=UUID.randomUUID();
        when(challenges.findActiveUserId(id,NOW)).thenReturn(Mono.just(17L));
        when(users.findById(17L)).thenReturn(Mono.just(Usuario.reconstitute(17L,"user","u@example.test",AccountStatus.ACTIVE,NOW,NOW,NOW)));
        when(credentials.findByUserId(17L)).thenReturn(Mono.just(Credential.reconstitute(17L,"bcrypt",CredentialStatus.ACTIVE,NOW,NOW,NOW)));
        when(challenges.reserveResend(eq(id),anyString(),eq(NOW),eq(NOW.plusSeconds(300)),eq(3))).thenReturn(Mono.just(false));
        when(audit.record("MFA_RESEND_LIMIT",17L)).thenReturn(Mono.empty());
        StepVerifier.create(service.resend(id)).verifyComplete();
        verifyNoInteractions(notifications);
    }

    @Test void disabledOrDeletedIdentityAndDisabledCredentialNeverReceiveSession() {
        for (AccountStatus status : new AccountStatus[] {AccountStatus.DISABLED,AccountStatus.DELETED}) {
            UUID id=UUID.randomUUID();
            when(challenges.consumeValid(eq(id),anyString(),eq(NOW),eq(5))).thenReturn(Mono.just(17L));
            when(audit.record("MFA_VALIDATED",17L)).thenReturn(Mono.empty());
            when(users.findById(17L)).thenReturn(Mono.just(Usuario.reconstitute(17L,"user","u@example.test",status,NOW,NOW,NOW)));
            StepVerifier.create(service.verify(id,"123456")).expectError(InvalidCredentialsException.class).verify();
        }
        UUID id=UUID.randomUUID();
        when(challenges.consumeValid(eq(id),anyString(),eq(NOW),eq(5))).thenReturn(Mono.just(17L));
        when(audit.record("MFA_VALIDATED",17L)).thenReturn(Mono.empty());
        when(users.findById(17L)).thenReturn(Mono.just(Usuario.reconstitute(17L,"user","u@example.test",AccountStatus.ACTIVE,NOW,NOW,NOW)));
        when(credentials.findByUserId(17L)).thenReturn(Mono.just(Credential.reconstitute(17L,"bcrypt",CredentialStatus.DISABLED,NOW,NOW,NOW)));
        StepVerifier.create(service.verify(id,"123456")).expectError(InvalidCredentialsException.class).verify();
        verify(sessions,never()).createForLogin(anyLong(),anyList());
    }
}
