package com.empresarial;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.reactive.AutoConfigureWebTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.reactive.server.WebTestClient;
import org.springframework.http.MediaType;
import com.empresarial.auth.application.port.in.AuthenticateUserUseCase;
import com.empresarial.auth.application.port.in.GetUserUseCase;
import com.empresarial.auth.application.port.in.RbacUseCase;
import com.empresarial.auth.application.port.in.RegisterUserUseCase;
import com.empresarial.auth.application.port.in.SessionUseCase;
import com.empresarial.auth.application.port.in.ChangePasswordUseCase;
import com.empresarial.auth.application.port.in.PasswordRecoveryUseCase;
import com.empresarial.auth.application.model.SessionView;
import com.empresarial.auth.application.model.SessionTokenResult;
import com.empresarial.auth.application.port.out.AccessTokenIssuer;
import com.empresarial.auth.domain.exception.InvalidCredentialsException;
import com.empresarial.auth.domain.exception.InvalidRefreshTokenException;
import com.empresarial.auth.domain.model.Usuario;
import com.empresarial.auth.domain.model.Rol;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

@SpringBootTest
@AutoConfigureWebTestClient
class MsAuthApplicationTests {
    private static final KeyPair TEST_JWT_KEYS = createTestKeyPair();

    @Autowired private WebTestClient webTestClient;
    @Autowired private AccessTokenIssuer tokenIssuer;
    @MockBean private AuthenticateUserUseCase authenticateUser;
    @MockBean private RegisterUserUseCase registerUser;
    @MockBean private GetUserUseCase getUser;
    @MockBean private RbacUseCase rbac;
    @MockBean private SessionUseCase sessions;
    @MockBean private ChangePasswordUseCase passwordChange;
    @MockBean private PasswordRecoveryUseCase passwordRecovery;

    @DynamicPropertySource
    static void applicationProperties(DynamicPropertyRegistry registry) {
        registry.add("JWT_ISSUER", () -> "ms-auth-test");
        registry.add("JWT_AUDIENCE", () -> "surtiensambles-test");
        registry.add("JWT_ALGORITHM", () -> "RS256");
        registry.add("JWT_ACCESS_TTL_SECONDS", () -> "300");
        registry.add("JWT_PRIVATE_KEY_BASE64", () -> Base64.getEncoder().encodeToString(TEST_JWT_KEYS.getPrivate().getEncoded()));
        registry.add("JWT_PUBLIC_KEY_BASE64", () -> Base64.getEncoder().encodeToString(TEST_JWT_KEYS.getPublic().getEncoded()));
        registry.add("DB_USER", () -> "test-user");
        registry.add("DB_PASSWORD", () -> "test-password");
        registry.add("spring.flyway.enabled", () -> false);
        registry.add("SESSION_ABSOLUTE_TTL_DAYS", () -> "30");
        registry.add("SESSION_REFRESH_TOKEN_TTL_DAYS", () -> "30");
    }

    private static KeyPair createTestKeyPair() {
        try {
            KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
            generator.initialize(2048, new SecureRandom());
            return generator.generateKeyPair();
        } catch (Exception failure) {
            throw new ExceptionInInitializerError(failure);
        }
    }

    @Test void contextLoads() { }

    @Test void mfaLoginChallengeDoesNotIssueSessionTokens() {
        UUID challenge = UUID.randomUUID();
        when(authenticateUser.authenticate("mfa-user", "example-password"))
                .thenReturn(Mono.just(com.empresarial.auth.application.model.AuthenticationResult.challenge(challenge)));
        webTestClient.post().uri("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                .bodyValue("{\"username\":\"mfa-user\",\"password\":\"example-password\"}")
                .exchange().expectStatus().isOk().expectBody()
                .jsonPath("$.mfaRequired").isEqualTo(true)
                .jsonPath("$.challengeId").isEqualTo(challenge.toString())
                .jsonPath("$.token").doesNotExist()
                .jsonPath("$.refreshToken").doesNotExist()
                .jsonPath("$.sessionId").doesNotExist();
    }

    @Test
    void malformedBearerAndInvalidRegistrationAreRejectedAtHttpBoundary() {
        webTestClient.get().uri("/api/auth/profile")
                .header("Authorization", "Bearer not.a.valid.jwt")
                .exchange().expectStatus().isUnauthorized();

        webTestClient.post().uri("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue("{}")
                .exchange().expectStatus().isBadRequest()
                .expectBody().jsonPath("$.code").isEqualTo("INVALID_INPUT");
        verifyNoInteractions(registerUser);
    }

    @Test
    void actuatorHealthIsProtectedByTheCatchAllSecurityRule() {
        webTestClient.get().uri("/actuator/health")
                .exchange().expectStatus().isUnauthorized();
    }

    @Test
    void publicRegistrationAndLoginRemainPublic() {
        when(registerUser.execute(any())).thenReturn(Mono.just(
                Usuario.register("demo", "demo@example.test", Instant.now()).withId(7L)));
        webTestClient.post().uri("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue("{\"username\":\"demo\",\"email\":\"demo@example.test\",\"password\":\"secret\"}")
                .exchange().expectStatus().isCreated();

        when(authenticateUser.authenticate("demo", "wrong"))
                .thenReturn(Mono.error(new InvalidCredentialsException()));
        webTestClient.post().uri("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue("{\"username\":\"demo\",\"password\":\"wrong\"}")
                .exchange().expectStatus().isUnauthorized()
                .expectBody().jsonPath("$.code").isEqualTo("INVALID_CREDENTIALS");

        when(sessions.refresh("bad-refresh-token")).thenReturn(reactor.core.publisher.Mono.error(new InvalidRefreshTokenException()));
        webTestClient.post().uri("/api/auth/refresh").contentType(MediaType.APPLICATION_JSON)
                .bodyValue("{\"refreshToken\":\"bad-refresh-token\"}")
                .exchange().expectStatus().isUnauthorized()
                .expectBody().jsonPath("$.code").isEqualTo("INVALID_REFRESH_TOKEN");

        when(sessions.refresh("good-refresh-token")).thenReturn(reactor.core.publisher.Mono.just(
                new SessionTokenResult("access-2", Instant.now().plusSeconds(300), 300,
                        "refresh-2", Instant.now().plusSeconds(86_400), UUID.randomUUID())));
        webTestClient.post().uri("/api/auth/refresh").contentType(MediaType.APPLICATION_JSON)
                .bodyValue("{\"refreshToken\":\"good-refresh-token\"}")
                .exchange().expectStatus().isOk().expectBody().jsonPath("$.refreshToken").isEqualTo("refresh-2");
    }

    @Test
    void protectedAndAdministrativeRoutesRequireTheirActualPermissionAuthorities() {
        webTestClient.get().uri("/api/roles").exchange().expectStatus().isUnauthorized();
        webTestClient.get().uri("/api/users/me").exchange().expectStatus().isUnauthorized();
        webTestClient.get().uri("/api/auth/sessions").exchange().expectStatus().isUnauthorized();

        String noPermissionToken = tokenIssuer.issue(7L, List.of()).value();
        webTestClient.get().uri("/api/roles").header("Authorization", "Bearer " + noPermissionToken)
                .header("X-Permissions", "ROLE_READ").exchange().expectStatus().isForbidden();

        String readerToken = tokenIssuer.issue(7L, List.of("ROLE_READ")).value();
        when(rbac.listRoles()).thenReturn(Flux.empty());
        webTestClient.get().uri("/api/roles").header("Authorization", "Bearer " + readerToken)
                .exchange().expectStatus().isOk();

        String managerToken = tokenIssuer.issue(7L, List.of("ROLE_MANAGE")).value();
        when(rbac.createRole("OPS", "Operations", null)).thenReturn(Mono.just(
                Rol.create("OPS", "Operations", null, Instant.now()).withId(5L)));
        webTestClient.post().uri("/api/roles").contentType(MediaType.APPLICATION_JSON)
                .header("Authorization", "Bearer " + managerToken)
                .bodyValue("{\"code\":\"OPS\",\"nombre\":\"Operations\"}")
                .exchange().expectStatus().isCreated();

        webTestClient.put().uri("/api/users/99/roles/2").header("Authorization", "Bearer " + readerToken)
                .header("X-Permissions", "USER_ROLE_MANAGE").exchange().expectStatus().isForbidden();

        when(getUser.execute(7L)).thenReturn(Mono.just(Usuario.register("demo", "demo@example.test", Instant.now()).withId(7L)));
        webTestClient.get().uri("/api/users/me").header("Authorization", "Bearer " + noPermissionToken)
                .header("X-User-Id", "99").exchange().expectStatus().isOk()
                .expectBody().jsonPath("$.id").isEqualTo(7);

        UUID sessionId = UUID.fromString("00000000-0000-0000-0000-000000000007");
        when(sessions.listSessions(7L)).thenReturn(reactor.core.publisher.Mono.just(List.of(
                new SessionView(sessionId, Instant.now(), Instant.now().plusSeconds(300), Instant.now(), null, null, true))));
        webTestClient.get().uri("/api/auth/sessions").header("Authorization", "Bearer " + noPermissionToken)
                .header("X-User-Id", "99").exchange().expectStatus().isOk()
                .expectBody().jsonPath("$[0].id").isEqualTo(sessionId.toString());
        webTestClient.post().uri("/api/auth/logout-all").header("Authorization", "Bearer " + noPermissionToken)
                .header("X-User-Id", "99").exchange().expectStatus().isNoContent();
        verify(sessions).revokeAll(7L);

        when(sessions.logout("current-refresh-token", 7L)).thenReturn(reactor.core.publisher.Mono.empty());
        webTestClient.post().uri("/api/auth/logout").contentType(MediaType.APPLICATION_JSON)
                .header("Authorization", "Bearer " + noPermissionToken).header("X-User-Id", "99")
                .bodyValue("{\"refreshToken\":\"current-refresh-token\"}")
                .exchange().expectStatus().isNoContent();
        verify(sessions).logout("current-refresh-token", 7L);

        when(sessions.revokeSession(sessionId, 7L)).thenReturn(reactor.core.publisher.Mono.empty());
        webTestClient.delete().uri("/api/auth/sessions/{id}", sessionId)
                .header("Authorization", "Bearer " + noPermissionToken).header("X-User-Id", "99")
                .exchange().expectStatus().isNoContent();
        verify(sessions).revokeSession(sessionId, 7L);
    }

    @Test
    void passwordEndpointsRespectAuthenticationAndKeepRecoveryResponseNeutral() {
        webTestClient.post().uri("/api/auth/password/change").contentType(MediaType.APPLICATION_JSON)
                .bodyValue("{\"currentPassword\":\"old-password\",\"newPassword\":\"new-password-123\"}")
                .exchange().expectStatus().isUnauthorized();

        when(passwordRecovery.requestRecovery("unknown@example.test")).thenReturn(Mono.empty());
        webTestClient.post().uri("/api/auth/password/recovery").contentType(MediaType.APPLICATION_JSON)
                .bodyValue("{\"email\":\"unknown@example.test\"}")
                .exchange().expectStatus().isOk()
                .expectBody().jsonPath("$.message").isEqualTo(
                        "If an eligible account exists, password reset instructions will be sent.");

        String principalToken = tokenIssuer.issue(7L, List.of()).value();
        when(passwordChange.change(7L, "old-password", "new-password-123")).thenReturn(Mono.empty());
        webTestClient.post().uri("/api/auth/password/change").contentType(MediaType.APPLICATION_JSON)
                .header("Authorization", "Bearer " + principalToken).header("X-User-Id", "99")
                .bodyValue("{\"currentPassword\":\"old-password\",\"newPassword\":\"new-password-123\"}")
                .exchange().expectStatus().isNoContent();
        verify(passwordChange).change(7L, "old-password", "new-password-123");
    }
}
