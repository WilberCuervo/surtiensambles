package com.empresarial.auth.application.service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.security.SecureRandom;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.util.HexFormat;

import com.empresarial.auth.application.model.AuthenticationResult;
import com.empresarial.auth.application.port.in.EffectivePermissionsUseCase;
import com.empresarial.auth.application.port.in.SessionUseCase;
import com.empresarial.auth.application.port.out.AuditPort;
import com.empresarial.auth.application.port.out.CredentialRepository;
import com.empresarial.auth.application.port.out.MfaChallengeRepository;
import com.empresarial.auth.application.port.out.NotificationPort;
import com.empresarial.auth.application.port.out.UsuarioRepository;
import com.empresarial.auth.domain.exception.InvalidCredentialsException;
import com.empresarial.auth.domain.valueobject.AccountStatus;
import reactor.core.publisher.Mono;

/** Coordinates MFA challenges; OTP verifiers use an external pepper and are consumed atomically. */
public final class MfaService {
    private static final SecureRandom RANDOM = new SecureRandom();
    private final MfaChallengeRepository challenges; private final UsuarioRepository users;
    private final CredentialRepository credentials; private final NotificationPort notifications;
    private final AuditPort audit; private final EffectivePermissionsUseCase permissions;
    private final SessionUseCase sessions; private final Clock clock; private final Duration ttl;
    private final AccountProtectionService protection;
    private final int maxAttempts, maxResends; private final byte[] pepper;
    public MfaService(MfaChallengeRepository challenges, UsuarioRepository users, CredentialRepository credentials,
            NotificationPort notifications, AuditPort audit, EffectivePermissionsUseCase permissions,
            SessionUseCase sessions, Clock clock, Duration ttl, int maxAttempts, int maxResends, String pepper) {
        this(challenges,users,credentials,notifications,audit,permissions,sessions,clock,ttl,maxAttempts,maxResends,pepper,null);
    }
    public MfaService(MfaChallengeRepository challenges, UsuarioRepository users, CredentialRepository credentials,
            NotificationPort notifications, AuditPort audit, EffectivePermissionsUseCase permissions,
            SessionUseCase sessions, Clock clock, Duration ttl, int maxAttempts, int maxResends, String pepper,
            AccountProtectionService protection) {
        this.challenges=challenges; this.users=users; this.credentials=credentials; this.notifications=notifications;
        this.audit=audit; this.permissions=permissions; this.sessions=sessions; this.clock=clock; this.ttl=ttl;
        this.maxAttempts=maxAttempts; this.maxResends=maxResends;
        this.protection=protection;
        if (pepper == null || pepper.length() < 32) throw new IllegalArgumentException("OTP pepper must be configured (32+ characters)");
        if (ttl == null || ttl.isZero() || ttl.isNegative() || maxAttempts < 1 || maxResends < 0)
            throw new IllegalArgumentException("Invalid MFA limits");
        this.pepper=pepper.getBytes(StandardCharsets.UTF_8);
    }
    public Mono<UUID> start(Long userId) {
        return users.findById(userId).filter(u -> u.getStatus()==AccountStatus.ACTIVE && u.getEmailVerifiedAt()!=null)
                .switchIfEmpty(Mono.error(new InvalidCredentialsException()))
                .flatMap(user -> create(user.getId(), user.getEmail(), true));
    }
    public Mono<AuthenticationResult> verify(UUID challengeId, String code) {
        if (challengeId==null || code==null || !code.matches("[0-9]{6}")) return Mono.error(new InvalidCredentialsException());
        Instant now=clock.instant(); String hash=hash(challengeId + ":" + code);
        Mono<Long> userId=protection == null ? challenges.consumeValid(challengeId,hash,now,maxAttempts)
                : challenges.findActiveUserId(challengeId,now)
                    .flatMap(id -> protection.ensureAllowed(id)
                            .then(Mono.defer(() -> challenges.consumeValid(challengeId,hash,now,maxAttempts))));
        return userId
                .switchIfEmpty(Mono.defer(() -> challenges.registerFailure(challengeId,now,maxAttempts)
                        .flatMap(count -> (protection == null || count == 0 ? Mono.<Long>empty() : challenges.findActiveUserId(challengeId,now))
                                .flatMap(id -> protection.failed(id))
                                .then(audit.record(count >= maxAttempts ? "MFA_BLOCKED" : "MFA_INVALID", null)))
                        .then(Mono.error(new InvalidCredentialsException()))))
                .flatMap(authenticatedUserId -> audit.record("MFA_VALIDATED",authenticatedUserId)
                        .then(protection == null ? Mono.empty() : protection.ensureAllowed(authenticatedUserId))
                        .then(users.findById(authenticatedUserId).filter(u -> u.getStatus()==AccountStatus.ACTIVE && u.getEmailVerifiedAt()!=null)
                                .switchIfEmpty(Mono.error(new InvalidCredentialsException())))
                        .flatMap(user -> credentials.findByUserId(authenticatedUserId).filter(c -> c.isActive())
                                .switchIfEmpty(Mono.error(new InvalidCredentialsException())))
                        .then(Mono.defer(() -> issue(authenticatedUserId))));
    }
    public Mono<Void> resend(UUID id) {
        Instant now=clock.instant();
        return challenges.findActiveUserId(id,now).switchIfEmpty(Mono.empty()).flatMap(userId ->
                (protection == null ? Mono.<Void>empty() : protection.ensureAllowed(userId))
                .then(users.findById(userId).filter(u -> u.getStatus()==AccountStatus.ACTIVE && u.getEmailVerifiedAt()!=null)
                        .flatMap(user -> credentials.findByUserId(userId).filter(c -> c.isActive()).map(c -> user)))
                .flatMap(user -> {
                    String code=code();
                    return challenges.reserveResend(id,hash(id+":"+code),now,now.plus(ttl),maxResends)
                            .flatMap(allowed -> allowed ? Mono.defer(() -> notifications.sendOtp(user.getEmail(),code))
                                    .then(Mono.defer(() -> audit.record("MFA_OTP_RESENT",userId)))
                                    .onErrorResume(error -> audit.record("MFA_DELIVERY_FAILED",userId).then(Mono.error(error)))
                                    : audit.record("MFA_RESEND_LIMIT",userId));
                })).then();
    }
    private Mono<UUID> create(Long userId,String email,boolean initial) {
        UUID id=UUID.randomUUID(); String code=code(); Instant now=clock.instant();
        return challenges.create(id,userId,hash(id+":"+code),now,now.plus(ttl))
                .then(Mono.defer(() -> notifications.sendOtp(email,code)))
                .then(Mono.defer(() -> audit.record(initial ? "MFA_REQUESTED" : "MFA_OTP_SENT",userId))).thenReturn(id)
                .onErrorResume(error -> audit.record("MFA_DELIVERY_FAILED",userId).then(Mono.error(error)));
    }
    private Mono<AuthenticationResult> issue(Long userId) {
        return permissions.effectivePermissions(userId).map(p->p.code().value()).distinct().collectList()
                .flatMap((List<String> codes)->sessions.createForLogin(userId,codes))
                .flatMap(result -> (protection == null ? Mono.<Void>empty() : protection.succeeded(userId)).thenReturn(result))
                .map(s->new AuthenticationResult(s.accessToken(),s.accessExpiresAt(),s.accessExpiresInSeconds(),s.refreshToken(),s.refreshExpiresAt(),s.sessionId()));
    }
    private static String code() { return String.format("%06d",RANDOM.nextInt(1_000_000)); }
    private String hash(String value) {
        try { Mac mac=Mac.getInstance("HmacSHA256"); mac.init(new SecretKeySpec(pepper,"HmacSHA256")); return HexFormat.of().formatHex(mac.doFinal(value.getBytes(StandardCharsets.UTF_8))); }
        catch (Exception e) { throw new IllegalStateException("OTP verifier unavailable"); }
    }
}
