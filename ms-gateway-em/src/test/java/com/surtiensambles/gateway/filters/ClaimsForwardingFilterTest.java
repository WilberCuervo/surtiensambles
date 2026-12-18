package com.surtiensambles.gateway.filters;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import org.springframework.web.server.ServerWebExchange;

import reactor.core.publisher.Mono;

class ClaimsForwardingFilterTest {

    @Test
    void removesClientSuppliedIdentityHeadersBeforeTheDownstreamRequest() {
        ServerWebExchange exchange = MockServerWebExchange.from(MockServerHttpRequest
                .post("/api/auth/login")
                .header("X-User-Id", "forged-user")
                .header("X-Authorities", "ADMIN")
                .header("X-Permissions", "USER_MANAGE")
                .build());
        AtomicReference<HttpHeaders> downstreamHeaders = new AtomicReference<>();

        new ClaimsForwardingFilter().filter(exchange, downstream -> {
            downstreamHeaders.set(downstream.getRequest().getHeaders());
            return Mono.empty();
        }).block();

        assertThat(downstreamHeaders.get())
                .doesNotContainKeys("X-User-Id", "X-Authorities", "X-Permissions");
    }
}
