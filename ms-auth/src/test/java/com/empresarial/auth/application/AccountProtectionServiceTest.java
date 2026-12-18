package com.empresarial.auth.application;

import static org.mockito.Mockito.*;
import static org.junit.jupiter.api.Assertions.assertThrows;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;
import com.empresarial.auth.application.port.out.AccountProtectionRepository;
import com.empresarial.auth.application.port.out.AuditPort;
import com.empresarial.auth.application.service.AccountProtectionService;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

class AccountProtectionServiceTest {
    private static final Instant NOW=Instant.parse("2026-01-01T00:00:00Z");
    private final AccountProtectionRepository repository=mock(AccountProtectionRepository.class);
    private final AuditPort audit=mock(AuditPort.class);
    private final AccountProtectionService service=new AccountProtectionService(repository,audit,Clock.fixed(NOW, ZoneOffset.UTC),3,Duration.ofMinutes(10));

    @Test void rejectsAuthenticationWhileLocked() {
        when(repository.isLocked(4L,NOW)).thenReturn(Mono.just(true));
        StepVerifier.create(service.ensureAllowed(4L)).expectError().verify();
    }
    @Test void propagatesPersistenceFailureInsteadOfIssuingAnAuthenticationDecision() {
        when(repository.isLocked(4L,NOW)).thenReturn(Mono.error(new IllegalStateException("storage unavailable")));
        StepVerifier.create(service.ensureAllowed(4L)).expectError(IllegalStateException.class).verify();
        when(repository.registerFailure(4L,NOW,3,NOW.plusSeconds(600))).thenReturn(Mono.error(new IllegalStateException("storage unavailable")));
        StepVerifier.create(service.failed(4L)).expectError(IllegalStateException.class).verify();
    }
    @Test void registersFailureAndAuditsLockAtThresholdWithoutSensitiveValues() {
        when(repository.registerFailure(4L,NOW,3,NOW.plusSeconds(600))).thenReturn(Mono.just(3));
        when(audit.record("AUTH_ACCOUNT_LOCKED",4L)).thenReturn(Mono.empty());
        StepVerifier.create(service.failed(4L)).verifyComplete();
        verify(audit).record("AUTH_ACCOUNT_LOCKED",4L);
        verify(repository).registerFailure(4L,NOW,3,NOW.plusSeconds(600));
    }
    @Test void resetsAfterSuccessfulAuthentication() {
        when(repository.reset(4L)).thenReturn(Mono.empty());
        StepVerifier.create(service.succeeded(4L)).verifyComplete();
        verify(repository).reset(4L);
    }
    @Test void rejectsNonPositiveConfiguration() {
        assertThrows(IllegalArgumentException.class,()->new AccountProtectionService(repository,audit,Clock.systemUTC(),0,Duration.ofMinutes(1)));
        assertThrows(IllegalArgumentException.class,()->new AccountProtectionService(repository,audit,Clock.systemUTC(),5,Duration.ZERO));
    }
}
