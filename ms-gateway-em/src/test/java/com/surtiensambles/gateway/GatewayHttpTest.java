package com.surtiensambles.gateway;

import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.HttpHeaders;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.reactive.server.WebTestClient;
import reactor.core.publisher.Mono;
import reactor.netty.DisposableServer;
import reactor.netty.http.server.HttpServer;

import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.Date;
import java.util.List;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class GatewayHttpTest {
    private static final String ORIGIN = "http://localhost:4200";
    private static final String SECOND_ORIGIN = "http://localhost:4300";
    private static KeyPair keys;
    private static DisposableServer downstream;

    @LocalServerPort
    private int port;
    private WebTestClient client;

    @BeforeEach
    void connectToServer() {
        client = WebTestClient.bindToServer().baseUrl("http://127.0.0.1:" + port).build();
    }

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) throws Exception {
        KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
        generator.initialize(2048);
        keys = generator.generateKeyPair();
        registry.add("jwt.public-key", () -> Base64.getEncoder().encodeToString(keys.getPublic().getEncoded()));
        registry.add("jwt.issuer", () -> "auth-test");
        registry.add("jwt.audience", () -> "gateway-test");
        registry.add("gateway.cors.allowed-origins", () -> ORIGIN + "," + SECOND_ORIGIN);
        registry.add("spring.cloud.gateway.server.webflux.httpclient.response-timeout", () -> "1s");
        downstream = HttpServer.create().host("127.0.0.1").port(0)
                .route(routes -> routes
                        .post("/api/auth/login", (request, response) -> response.status(202)
                                .send(request.receive().retain()))
                        .get("/api/users/me", (request, response) -> {
                            var headers = request.requestHeaders();
                            boolean valid = headers.contains(HttpHeaders.AUTHORIZATION)
                                    && !headers.contains("X-User-Id") && !headers.contains("X-Authorities")
                                    && !headers.contains("X-Permissions");
                            return response.status(valid ? 200 : 400).sendString(Mono.just("profile"));
                        })
                        .get("/api/roles", (request, response) -> response.status(403).send())
                        .post("/api/auth/refresh", (request, response) ->
                                Mono.delay(Duration.ofSeconds(3)).then(response.status(200).send().then())))
                .bindNow();
        registry.add("gateway.auth-uri", () -> "http://127.0.0.1:" + downstream.port());
    }

    @AfterAll
    static void stopDownstream() {
        if (downstream != null) downstream.disposeNow();
    }

    @Test
    void healthIsPublicAndLimited() {
        client.get().uri("/actuator/health").exchange().expectStatus().isOk()
                .expectBody().jsonPath("$.status").isEqualTo("UP").jsonPath("$.components").doesNotExist();
        client.get().uri("/actuator/env").exchange().expectStatus().isUnauthorized();
    }

    @Test
    void allowedPreflightUsesRequestOriginWithoutCredentials() {
        client.options().uri("/api/users/me").header(HttpHeaders.ORIGIN, SECOND_ORIGIN)
                .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "GET")
                .header(HttpHeaders.ACCESS_CONTROL_REQUEST_HEADERS, "Authorization")
                .exchange().expectStatus().isOk()
                .expectHeader().valueEquals(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, SECOND_ORIGIN)
                .expectHeader().doesNotExist(HttpHeaders.ACCESS_CONTROL_ALLOW_CREDENTIALS);
    }

    @Test
    void rejectsUntrustedOrigin() {
        client.options().uri("/api/users/me").header(HttpHeaders.ORIGIN, "https://untrusted.example")
                .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "GET")
                .exchange().expectStatus().isForbidden()
                .expectHeader().doesNotExist(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN);
    }

    @Test
    void unauthorizedResponsePreservesCors() {
        client.get().uri("/api/users/me").header(HttpHeaders.ORIGIN, ORIGIN)
                .exchange().expectStatus().isUnauthorized()
                .expectHeader().valueEquals(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, ORIGIN);
        client.get().uri("/api/auth/login").exchange().expectStatus().isUnauthorized();
        client.get().uri("/api/users/me").header(HttpHeaders.ORIGIN, ORIGIN)
                .headers(headers -> headers.setBearerAuth("invalid"))
                .exchange().expectStatus().isUnauthorized()
                .expectHeader().valueEquals(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, ORIGIN);
    }

    @Test
    void publicLoginPreservesMethodBodyAndStatus() {
        client.post().uri("/api/auth/login").header(HttpHeaders.ORIGIN, ORIGIN).bodyValue("{}")
                .exchange().expectStatus().isAccepted()
                .expectHeader().valueEquals(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, ORIGIN)
                .expectBody(String.class).isEqualTo("{}");
    }

    @Test
    void validJwtRoutesProfileAndRemovesForgedHeaders() throws Exception {
        String bearer = token();
        client.get().uri("/api/users/me").headers(headers -> headers.setBearerAuth(bearer))
                .header("X-User-Id", "123").header("X-Authorities", "ADMIN")
                .header("X-Permissions", "ROLE_MANAGE")
                .exchange().expectStatus().isOk().expectBody(String.class).isEqualTo("profile");
    }

    @Test
    void downstreamForbiddenPreservesCors() throws Exception {
        String bearer = token();
        client.get().uri("/api/roles").headers(headers -> headers.setBearerAuth(bearer))
                .header(HttpHeaders.ORIGIN, ORIGIN).exchange().expectStatus().isForbidden()
                .expectHeader().valueEquals(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, ORIGIN);
    }

    @Test
    void slowDownstreamReturnsGatewayTimeout() {
        client.post().uri("/api/auth/refresh").header(HttpHeaders.ORIGIN, ORIGIN)
                .exchange().expectStatus().isEqualTo(504)
                .expectHeader().valueEquals(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, ORIGIN);
    }

    private String token() throws Exception {
        Instant now = Instant.now();
        SignedJWT jwt = new SignedJWT(new JWSHeader(JWSAlgorithm.RS256), new JWTClaimsSet.Builder()
                .issuer("auth-test").audience("gateway-test").subject("7").jwtID("test-token")
                .issueTime(Date.from(now)).expirationTime(Date.from(now.plusSeconds(300)))
                .claim("permissions", List.of("USER_READ")).build());
        jwt.sign(new RSASSASigner(keys.getPrivate()));
        return jwt.serialize();
    }
}
