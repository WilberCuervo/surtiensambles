package com.empresarial.auth.application.service;

import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;

import com.empresarial.auth.application.model.SessionTokenResult;
import com.empresarial.auth.application.model.SessionView;
import com.empresarial.auth.application.port.in.EffectivePermissionsUseCase;
import com.empresarial.auth.application.port.in.SessionUseCase;
import com.empresarial.auth.application.port.out.AccessTokenIssuer;
import com.empresarial.auth.application.port.out.CredentialRepository;
import com.empresarial.auth.application.port.out.RefreshTokenCrypto;
import com.empresarial.auth.application.port.out.RefreshTokenRepository;
import com.empresarial.auth.application.port.out.SessionRepository;
import com.empresarial.auth.application.port.out.TransactionRunner;
import com.empresarial.auth.application.port.out.UsuarioRepository;
import com.empresarial.auth.domain.exception.InvalidRefreshTokenException;
import com.empresarial.auth.domain.model.AuthSession;
import com.empresarial.auth.domain.model.Credential;
import com.empresarial.auth.domain.model.RefreshTokenRecord;
import com.empresarial.auth.domain.model.Usuario;
import com.empresarial.auth.domain.valueobject.AccountStatus;
import com.empresarial.auth.domain.valueobject.CredentialStatus;
import com.empresarial.auth.domain.valueobject.RefreshTokenStatus;
import com.empresarial.auth.domain.valueobject.SessionStatus;
import reactor.core.publisher.Mono;

/** Coordinates login sessions, one-time refresh rotation, and revocation through ports. */
public final class SessionService implements SessionUseCase {
    private static final String LOGOUT_REASON = "LOGOUT";
    private static final String USER_REQUEST_REASON = "USER_REQUEST";
    private final SessionRepository sessions;
    private final RefreshTokenRepository refreshTokens;
    private final RefreshTokenCrypto tokenCrypto;
    private final TransactionRunner transactions;
    private final UsuarioRepository users;
    private final CredentialRepository credentials;
    private final EffectivePermissionsUseCase permissions;
    private final AccessTokenIssuer accessTokens;
    private final Clock clock;
    private final int absoluteTtlDays;
    private final int refreshTokenTtlDays;

    public SessionService(SessionRepository sessions, RefreshTokenRepository refreshTokens,
            RefreshTokenCrypto tokenCrypto, TransactionRunner transactions, UsuarioRepository users,
            CredentialRepository credentials, EffectivePermissionsUseCase permissions,
            AccessTokenIssuer accessTokens, Clock clock, int absoluteTtlDays, int refreshTokenTtlDays) {
        this.sessions = sessions;
        this.refreshTokens = refreshTokens;
        this.tokenCrypto = tokenCrypto;
        this.transactions = transactions;
        this.users = users;
        this.credentials = credentials;
        this.permissions = permissions;
        this.accessTokens = accessTokens;
        this.clock = clock;
        if (absoluteTtlDays < 1 || absoluteTtlDays > 365 || refreshTokenTtlDays < 1
                || refreshTokenTtlDays > absoluteTtlDays) throw new IllegalArgumentException("session TTL configuration is invalid");
        this.absoluteTtlDays = absoluteTtlDays;
        this.refreshTokenTtlDays = refreshTokenTtlDays;
    }

    @Override
    public Mono<SessionTokenResult> createForLogin(Long userId, List<String> permissionCodes) {
        return transactions.inTransaction(Mono.defer(() -> {
            // PostgreSQL stores timestamptz with microsecond precision. Return the same expiration on login and refresh.
            Instant now = clock.instant().truncatedTo(ChronoUnit.MICROS);
            UUID sessionId = UUID.randomUUID();
            UUID familyId = UUID.randomUUID();
            Instant sessionExpires = now.plusSeconds(absoluteTtlDays * 86_400L);
            Instant refreshExpires = now.plusSeconds(refreshTokenTtlDays * 86_400L);
            if (refreshExpires.isAfter(sessionExpires)) refreshExpires = sessionExpires;
            String rawToken = tokenCrypto.generate();
            String hash = tokenCrypto.hash(rawToken);
            AuthSession session = AuthSession.create(sessionId, userId, now, sessionExpires);
            RefreshTokenRecord refresh = new RefreshTokenRecord(hash, sessionId, familyId,
                    RefreshTokenStatus.ACTIVE, now, refreshExpires, null, null, null);
            Instant finalRefreshExpires = refreshExpires;
            return sessions.save(session).then(refreshTokens.save(refresh))
                    .map(saved -> result(userId, permissionCodes, rawToken, finalRefreshExpires, sessionId));
        }));
    }

    @Override
    public Mono<SessionTokenResult> refresh(String refreshToken) {
        if (refreshToken == null || refreshToken.isBlank() || refreshToken.length() > 512) {
            return Mono.error(new InvalidRefreshTokenException());
        }
        String oldHash = tokenCrypto.hash(refreshToken);
        return transactions.inTransaction(Mono.defer(() -> refreshTokens.findByHashForUpdate(oldHash)
                .flatMap(old -> rotateLocked(old, oldHash))
                .switchIfEmpty(Mono.just(RotationOutcome.invalid()))))
                .flatMap(outcome -> outcome.reused
                        ? Mono.error(new InvalidRefreshTokenException())
                        : outcome.result == null ? Mono.error(new InvalidRefreshTokenException())
                        : Mono.just(outcome.result));
    }

    private Mono<RotationOutcome> rotateLocked(RefreshTokenRecord old, String oldHash) {
        Instant now = clock.instant();
        if (old.status() == RefreshTokenStatus.CONSUMED) {
            return refreshTokens.revokeByFamily(old.familyId(), now, "REFRESH_TOKEN_REUSE")
                    .thenReturn(RotationOutcome.detectedReuse());
        }
        if (old.status() != RefreshTokenStatus.ACTIVE || !old.expiresAt().isAfter(now)) {
            return Mono.just(RotationOutcome.invalid());
        }
        return sessions.findByIdForUpdate(old.sessionId())
                .flatMap(session -> {
                    if (session.status() != SessionStatus.ACTIVE || !session.expiresAt().isAfter(now)) {
                        return Mono.just(RotationOutcome.invalid());
                    }
                    return users.findById(session.userId())
                            .flatMap(user -> credentials.findByUserId(user.getId())
                                    .flatMap(credential -> eligible(user, credential)
                                            ? issueRotated(old, oldHash, session, user, now)
                                            : revokeAndInvalidate(session, old, now)))
                                    .switchIfEmpty(Mono.defer(() -> revokeAndInvalidate(session, old, now)));
                })
                .switchIfEmpty(Mono.just(RotationOutcome.invalid()));
    }

    private Mono<RotationOutcome> issueRotated(RefreshTokenRecord old, String oldHash,
            AuthSession session, Usuario user, Instant now) {
        return permissions.effectivePermissions(user.getId()).map(p -> p.code().value()).distinct().collectList()
                .flatMap(codes -> {
                    String replacementRaw = tokenCrypto.generate();
                    String replacementHash = tokenCrypto.hash(replacementRaw);
                    Instant replacementExpires = old.expiresAt();
                    RefreshTokenRecord replacement = new RefreshTokenRecord(replacementHash, session.id(),
                            old.familyId(), RefreshTokenStatus.ACTIVE, now, replacementExpires, null, null, null);
                    return refreshTokens.consume(oldHash, replacementHash, now)
                            .flatMap(updated -> updated == 0 ? Mono.just(RotationOutcome.invalid())
                                    : refreshTokens.save(replacement)
                                            .then(sessions.touchActive(session.id(), now))
                                            .flatMap(touched -> touched == 0
                                                    ? Mono.error(new InvalidRefreshTokenException())
                                                    : Mono.just(RotationOutcome.success(result(user.getId(), codes,
                                                            replacementRaw, replacementExpires, session.id())))));
                });
    }

    private Mono<RotationOutcome> revokeAndInvalidate(AuthSession session, RefreshTokenRecord token, Instant now) {
        return refreshTokens.revokeByFamily(token.familyId(), now, "ACCOUNT_INELIGIBLE")
                .then(sessions.revoke(session.id(), now, "ACCOUNT_INELIGIBLE"))
                .thenReturn(RotationOutcome.invalid());
    }

    private boolean eligible(Usuario user, Credential credential) {
        return user.getStatus() == AccountStatus.ACTIVE && credential.getStatus() == CredentialStatus.ACTIVE;
    }

    private SessionTokenResult result(Long userId, List<String> codes, String refreshToken,
            Instant refreshExpires, UUID sessionId) {
        var access = accessTokens.issue(userId, codes);
        return new SessionTokenResult(access.value(), access.expiresAt(), access.expiresInSeconds(),
                refreshToken, refreshExpires, sessionId);
    }

    @Override
    public Mono<Void> logout(String rawRefreshToken, Long authenticatedUserId) {
        if (rawRefreshToken == null || rawRefreshToken.isBlank() || rawRefreshToken.length() > 512) return Mono.empty();
        String hash = tokenCrypto.hash(rawRefreshToken);
        Instant now = clock.instant();
        return transactions.inTransaction(Mono.defer(() -> refreshTokens.findByHashForUpdate(hash)
                .flatMap(token -> sessions.findById(token.sessionId())
                        .filter(session -> session.userId().equals(authenticatedUserId))
                        .flatMap(session -> refreshTokens.revokeBySession(session.id(), now)
                                .then(sessions.revoke(session.id(), now, LOGOUT_REASON))))
                .then()).then());
    }

    @Override
    public Mono<List<SessionView>> listSessions(Long authenticatedUserId) {
        Instant now = clock.instant();
        return sessions.findByUserId(authenticatedUserId)
                .map(s -> new SessionView(s.id(), s.createdAt(), s.expiresAt(), s.lastActivityAt(),
                        s.revokedAt(), s.revocationReason(), s.status() == SessionStatus.ACTIVE && s.expiresAt().isAfter(now)))
                .collectList();
    }

    @Override
    public Mono<Void> revokeSession(UUID sessionId, Long authenticatedUserId) {
        Instant now = clock.instant();
        return transactions.inTransaction(Mono.defer(() -> sessions.findById(sessionId)
                .filter(session -> session.userId().equals(authenticatedUserId))
                .flatMap(session -> refreshTokens.revokeBySession(sessionId, now)
                        .then(sessions.revoke(sessionId, now, USER_REQUEST_REASON)))
                .then()).then());
    }

    @Override
    public Mono<Void> revokeAll(Long authenticatedUserId) {
        Instant now = clock.instant();
        return transactions.inTransaction(Mono.defer(() -> refreshTokens.revokeByUserId(authenticatedUserId, now)
                .then(sessions.revokeAllByUserId(authenticatedUserId, now, USER_REQUEST_REASON)).then())).then();
    }

    private record RotationOutcome(SessionTokenResult result, boolean reused) {
        static RotationOutcome success(SessionTokenResult result) { return new RotationOutcome(result, false); }
        static RotationOutcome invalid() { return new RotationOutcome(null, false); }
        static RotationOutcome detectedReuse() { return new RotationOutcome(null, true); }
    }
}
