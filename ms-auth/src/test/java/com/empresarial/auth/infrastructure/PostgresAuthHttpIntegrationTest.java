package com.empresarial.auth.infrastructure;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.reactive.AutoConfigureWebTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.r2dbc.core.DatabaseClient;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.reactive.server.EntityExchangeResult;
import org.springframework.test.web.reactive.server.WebTestClient;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.empresarial.auth.application.port.out.AccessTokenVerifier;
import com.empresarial.auth.application.port.out.AccessTokenIssuer;
import com.empresarial.auth.application.port.out.CredentialRepository;
import com.empresarial.auth.application.port.out.RefreshTokenCrypto;
import com.empresarial.auth.application.port.out.RefreshTokenRepository;
import com.empresarial.auth.application.port.out.SessionRepository;
import com.empresarial.auth.application.port.out.TransactionRunner;
import com.empresarial.auth.application.port.out.UsuarioRepository;
import com.empresarial.auth.application.port.out.PasswordHasher;
import com.empresarial.auth.application.port.in.EffectivePermissionsUseCase;
import com.empresarial.auth.application.port.in.RbacUseCase;
import com.empresarial.auth.application.port.in.SessionUseCase;
import com.empresarial.auth.application.service.MfaService;
import com.empresarial.auth.application.service.SessionService;
import com.empresarial.auth.application.usecase.auth.LoginUseCase;
import com.empresarial.auth.infrastructure.entrypoints.reactiveweb.dto.AuthResponse;
import reactor.test.StepVerifier;

/** HTTP contract and real R2DBC transactions. Use only a disposable AUTH-R database. */
@EnabledIfEnvironmentVariable(named = "MSAUTH_PG_IT", matches = "true")
@SpringBootTest
@AutoConfigureWebTestClient
class PostgresAuthHttpIntegrationTest {
    private static final KeyPair KEYS = keys();
    private static final Duration WAIT = Duration.ofSeconds(15);
    private static final String PASSWORD = "Integration-example-123!";
    @Autowired WebTestClient web;
    @Autowired ObjectMapper json;
    @Autowired DatabaseClient db;
    @Autowired RefreshTokenCrypto crypto;
    @Autowired AccessTokenVerifier verifier;
    @Autowired AccessTokenIssuer issuer;
    @Autowired SessionRepository sessions;
    @Autowired RefreshTokenRepository tokens;
    @Autowired TransactionRunner transactions;
    @Autowired UsuarioRepository users;
    @Autowired CredentialRepository credentials;
    @Autowired EffectivePermissionsUseCase permissions;
    @Autowired RbacUseCase rbac;
    @Autowired SessionUseCase sessionUseCase;
    @Autowired PasswordHasher passwordHasher;
    @Autowired MfaService mfa;
    @MockBean JavaMailSender mail;

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        String database = System.getenv("DB_NAME");
        if (database == null || !database.matches("auth_r_it_[a-zA-Z0-9_]+")) {
            throw new IllegalStateException("Use a dedicated auth_r_it_ test database");
        }
        registry.add("JWT_ISSUER", () -> "auth-integration-test");
        registry.add("JWT_AUDIENCE", () -> "surtiensambles-test");
        registry.add("JWT_ALGORITHM", () -> "RS256");
        registry.add("JWT_ACCESS_TTL_SECONDS", () -> "300");
        registry.add("JWT_PRIVATE_KEY_BASE64", () -> Base64.getEncoder().encodeToString(KEYS.getPrivate().getEncoded()));
        registry.add("JWT_PUBLIC_KEY_BASE64", () -> Base64.getEncoder().encodeToString(KEYS.getPublic().getEncoded()));
        registry.add("SESSION_ABSOLUTE_TTL_DAYS", () -> "30");
        registry.add("SESSION_REFRESH_TOKEN_TTL_DAYS", () -> "7");
        registry.add("spring.flyway.enabled", () -> true);
        registry.add("spring.flyway.baseline-on-migrate", () -> false);
        registry.add("auth.mail.enabled", () -> true);
        registry.add("management.health.mail.enabled", () -> false);
        registry.add("auth.mail.from", () -> "auth@example.test");
        registry.add("auth.mail.verification-base-url", () -> "");
        registry.add("auth.mfa.enabled", () -> false);
    }

    @Test
    void fullMigrationsRegistrationVerificationRbacAndRotation() throws Exception {
        assertEquals(6L, count("SELECT count(*) FROM flyway_schema_history WHERE success AND version IN ('1','2','3','4','5','6')"));
        var account = registerAndVerify();
        long roleId = grantPermission(account.id());
        AuthResponse first = login(account);
        assertEquals("Bearer", first.tokenType());
        assertFalse(first.mfaRequired());
        assertTrue(first.expiresAt().isAfter(Instant.now()));
        assertTrue(first.refreshExpiresAt().isAfter(first.expiresAt()));
        assertEquals(List.of("ROLE_READ"), verifier.verify(first.token()).block(WAIT).permissions());
        web.get().uri("/api/users/me").headers(h -> h.setBearerAuth(first.token())).exchange()
                .expectStatus().isOk().expectBody().jsonPath("$.id").isEqualTo(account.id());
        rbac.revokeRole(account.id(), roleId).block(WAIT);
        AuthResponse rotated = success(refresh(first.refreshToken()));
        assertEquals(first.sessionId(), rotated.sessionId());
        assertNotEquals(first.refreshToken(), rotated.refreshToken());
        assertEquals(first.refreshExpiresAt(), rotated.refreshExpiresAt());
        assertTrue(verifier.verify(rotated.token()).block(WAIT).permissions().isEmpty());
        assertEquals("CONSUMED", tokenStatus(first.refreshToken()));
        assertEquals("ACTIVE", tokenStatus(rotated.refreshToken()));
        assertEquals(0L, db.sql("SELECT count(*) FROM auth_refresh_token WHERE token_hash=:raw")
                .bind("raw", rotated.refreshToken()).map((r,m) -> r.get(0,Long.class)).one().block(WAIT));
        assertEquals(401, refresh(first.refreshToken()).getStatus().value());
        assertEquals("REVOKED", tokenStatus(rotated.refreshToken()));
        assertEquals("REFRESH_TOKEN_REUSE", sessionReason(first.sessionId()));
    }

    @Test
    void simultaneousHttpRefreshRevokesExactlyTheReusedFamily() throws Exception {
        var account = registerAndVerify();
        AuthResponse initial = login(account), independent = login(account);
        AuthResponse otherUser = login(registerAndVerify());
        var barrier = new CyclicBarrier(2);
        try (var executor = Executors.newFixedThreadPool(2)) {
            var one = executor.submit(() -> { barrier.await(5, TimeUnit.SECONDS); return refresh(initial.refreshToken()); });
            var two = executor.submit(() -> { barrier.await(5, TimeUnit.SECONDS); return refresh(initial.refreshToken()); });
            var first = one.get(15, TimeUnit.SECONDS);
            var second = two.get(15, TimeUnit.SECONDS);
            assertEquals(List.of(200,401), java.util.stream.Stream.of(first,second)
                    .map(r -> r.getStatus().value()).sorted().toList());
            AuthResponse replacement = success(first.getStatus().is2xxSuccessful() ? first : second);
            assertEquals(initial.sessionId(), replacement.sessionId());
            assertEquals("CONSUMED", tokenStatus(initial.refreshToken()));
            assertEquals("REVOKED", tokenStatus(replacement.refreshToken()));
            assertEquals(1L, db.sql("SELECT count(*) FROM auth_refresh_token old JOIN auth_refresh_token replacement " +
                    "ON old.replaced_by_hash=replacement.token_hash AND old.family_id=replacement.family_id " +
                    "WHERE old.token_hash=:old AND replacement.token_hash=:replacement")
                    .bind("old", crypto.hash(initial.refreshToken())).bind("replacement", crypto.hash(replacement.refreshToken()))
                    .map((r,m)->r.get(0,Long.class)).one().block(WAIT));
            assertEquals("REFRESH_TOKEN_REUSE", sessionReason(initial.sessionId()));
            assertEquals(0L, db.sql("SELECT count(*) FROM auth_refresh_token WHERE session_id=:id AND status='ACTIVE'")
                    .bind("id", initial.sessionId()).map((r,m)->r.get(0,Long.class)).one().block(WAIT));
            assertEquals("ACTIVE", tokenStatus(independent.refreshToken()));
            assertEquals("ACTIVE", tokenStatus(otherUser.refreshToken()));
        }
    }

    @Test
    void rejectedPersistenceRollsBackConsumptionAndRetainsOriginalToken() {
        var account = registerAndVerify();
        AuthResponse original = login(account);
        RefreshTokenCrypto collidingCrypto = new RefreshTokenCrypto() {
            @Override public String generate() { return original.refreshToken(); }
            @Override public String hash(String token) { return crypto.hash(token); }
        };
        var service = new SessionService(sessions, tokens, collidingCrypto, transactions, users,
                credentials, permissions, issuer, java.time.Clock.systemUTC(), 30, 7);
        StepVerifier.create(service.refresh(original.refreshToken())).expectError().verify(WAIT);
        assertEquals("ACTIVE", tokenStatus(original.refreshToken()));
        assertEquals(1L, db.sql("SELECT count(*) FROM auth_refresh_token WHERE token_hash=:hash AND consumed_at IS NULL AND replaced_by_hash IS NULL")
                .bind("hash", crypto.hash(original.refreshToken())).map((r,m)->r.get(0,Long.class)).one().block(WAIT));
        assertEquals(1L, db.sql("SELECT count(*) FROM auth_refresh_token WHERE session_id=:id")
                .bind("id", original.sessionId()).map((r,m)->r.get(0,Long.class)).one().block(WAIT));
        assertEquals(200, refresh(original.refreshToken()).getStatus().value());
    }

    @Test
    void expirationAndLogoutAreEnforcedWithoutRevokingOtherUsers() {
        var account = registerAndVerify();
        AuthResponse refreshExpired = login(account);
        changeExpiry("auth_refresh_token", refreshExpired.sessionId());
        assertEquals(401, refresh(refreshExpired.refreshToken()).getStatus().value());
        AuthResponse absoluteExpired = login(account);
        changeExpiry("auth_session", absoluteExpired.sessionId());
        assertEquals(401, refresh(absoluteExpired.refreshToken()).getStatus().value());

        AuthResponse active = login(account);
        AuthResponse other = login(registerAndVerify());
        logout(other.token(), active.refreshToken());
        assertEquals("ACTIVE", tokenStatus(active.refreshToken()));
        logout(active.token(), active.refreshToken());
        assertEquals("LOGOUT", sessionReason(active.sessionId()));
        assertEquals("REVOKED", tokenStatus(active.refreshToken()));
        assertEquals(401, refresh(active.refreshToken()).getStatus().value());
        assertEquals("ACTIVE", tokenStatus(other.refreshToken()));
    }

    @Test
    void mfaOtpIsDeliveredThroughMockSmtpAndConsumedOnce() throws Exception {
        var account = registerAndVerify();
        clearInvocations(mail);
        var loginWithMfa = new LoginUseCase(users, credentials, passwordHasher, permissions, sessionUseCase, mfa, true);
        var pending = loginWithMfa.authenticate(account.username(), PASSWORD).block(WAIT);
        assertTrue(pending.mfaRequired());
        assertNull(pending.accessToken());
        assertNull(pending.refreshToken());
        UUID challenge = pending.challengeId();
        var captured = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(mail).send(captured.capture());
        String text = captured.getValue().getText();
        var matcher = java.util.regex.Pattern.compile("\\b[0-9]{6}\\b").matcher(text);
        assertTrue(matcher.find());
        String code = matcher.group();
        var payload = Map.of("challengeId", challenge, "code", code);
        AuthResponse session = success(post("/api/auth/mfa/verify", payload));
        assertEquals("ACTIVE", tokenStatus(session.refreshToken()));
        assertEquals(401, post("/api/auth/mfa/verify", payload).getStatus().value());
    }

    private Account registerAndVerify() {
        String username = "it_" + UUID.randomUUID().toString().replace("-", "");
        String email = username + "@example.test";
        JsonNode registration = web.post().uri("/api/auth/register")
                .bodyValue(Map.of("username",username,"email",email,"password",PASSWORD))
                .exchange().expectStatus().isCreated().expectBody(JsonNode.class).returnResult().getResponseBody();
        long id = registration.path("id").asLong();
        clearInvocations(mail);
        assertEquals(202, post("/api/auth/email/verification", Map.of("email",email)).getStatus().value());
        var captured = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(mail).send(captured.capture());
        String line = captured.getValue().getText().lines()
                .filter(value -> value.contains("confirmation endpoint: ")).findFirst().orElseThrow();
        String token = line.substring(line.indexOf("confirmation endpoint: ") + "confirmation endpoint: ".length()).trim();
        web.post().uri("/api/auth/email/verification/confirm").bodyValue(Map.of("token",token))
                .exchange().expectStatus().isOk().expectBody().jsonPath("$.verified").isEqualTo(true);
        web.post().uri("/api/auth/email/verification/confirm").bodyValue(Map.of("token",token))
                .exchange().expectStatus().isOk().expectBody().jsonPath("$.verified").isEqualTo(false);
        return new Account(id, username);
    }

    private long grantPermission(long id) {
        var role = rbac.createRole("IT_" + id, "Integration role", null).block(WAIT);
        var permission = rbac.listPermissions().filter(p -> p.code().value().equals("ROLE_READ")).next()
                .switchIfEmpty(reactor.core.publisher.Mono.defer(() -> rbac.createPermission("ROLE_READ", "Role read", null)))
                .block(WAIT);
        rbac.associatePermission(role.id(), permission.id()).block(WAIT);
        rbac.assignRole(id, role.id()).block(WAIT);
        StepVerifier.create(rbac.assignRole(id, role.id())).expectError().verify(WAIT);
        return role.id();
    }

    private AuthResponse login(Account account) {
        return success(post("/api/auth/login", Map.of("username",account.username(),"password",PASSWORD)));
    }

    private EntityExchangeResult<byte[]> post(String uri, Object body) {
        return web.post().uri(uri).bodyValue(body).exchange().expectBody().returnResult();
    }

    private EntityExchangeResult<byte[]> refresh(String token) {
        return post("/api/auth/refresh", Map.of("refreshToken",token));
    }

    private AuthResponse success(EntityExchangeResult<byte[]> result) {
        assertEquals(200, result.getStatus().value());
        try { return json.readValue(result.getResponseBody(), AuthResponse.class); }
        catch (Exception ex) { throw new AssertionError("Invalid authentication response: " + ex.getClass().getName()); }
    }

    private String tokenStatus(String raw) {
        return db.sql("SELECT status FROM auth_refresh_token WHERE token_hash=:hash").bind("hash",crypto.hash(raw))
                .map((r,m)->r.get("status",String.class)).one().block(WAIT);
    }

    private String sessionReason(UUID session) {
        return db.sql("SELECT revocation_reason FROM auth_session WHERE id=:id").bind("id",session)
                .map((r,m)->r.get("revocation_reason",String.class)).one().block(WAIT);
    }

    private void logout(String access, String refresh) {
        web.post().uri("/api/auth/logout").headers(h -> h.setBearerAuth(access))
                .bodyValue(Map.of("refreshToken",refresh)).exchange().expectStatus().isNoContent();
    }

    private void changeExpiry(String table, UUID session) {
        String idColumn = table.equals("auth_session") ? "id" : "session_id";
        String sql = "UPDATE " + table + " SET created_at=now()-interval '2 days', expires_at=now()-interval '1 day' WHERE " + idColumn + "=:id";
        db.sql(sql).bind("id",session).fetch().rowsUpdated().block(WAIT);
    }

    private long count(String sql) {
        return db.sql(sql).map((r,m)->r.get(0,Long.class)).one().block(WAIT);
    }

    private static KeyPair keys() {
        try {
            var generator = KeyPairGenerator.getInstance("RSA");
            generator.initialize(2048);
            return generator.generateKeyPair();
        } catch (Exception ex) { throw new IllegalStateException("Cannot generate test RSA key pair",ex); }
    }
    private record Account(long id, String username) { }
}
