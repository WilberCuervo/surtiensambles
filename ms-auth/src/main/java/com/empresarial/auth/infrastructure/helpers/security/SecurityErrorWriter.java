package com.empresarial.auth.infrastructure.helpers.security;

import java.time.LocalDateTime;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.empresarial.auth.infrastructure.entrypoints.reactiveweb.exception.ApiError;
import reactor.core.publisher.Mono;

@Component
public class SecurityErrorWriter {
    private static final String CORRELATION_ID = "X-Correlation-Id";
    private final ObjectMapper objectMapper;
    public SecurityErrorWriter(ObjectMapper objectMapper) { this.objectMapper = objectMapper; }

    public Mono<Void> unauthorized(ServerWebExchange exchange, AuthenticationException ignored) {
        return write(exchange, HttpStatus.UNAUTHORIZED, "UNAUTHORIZED", "Authentication is required");
    }

    public Mono<Void> forbidden(ServerWebExchange exchange, AccessDeniedException ignored) {
        return write(exchange, HttpStatus.FORBIDDEN, "FORBIDDEN", "You are not authorized to access this resource");
    }

    private Mono<Void> write(ServerWebExchange exchange, HttpStatus status, String code, String message) {
        String correlationId = normalizeCorrelationId(exchange.getRequest().getHeaders().getFirst(CORRELATION_ID));
        ApiError error = ApiError.builder().timestamp(LocalDateTime.now()).status(status.value())
                .error(status.getReasonPhrase()).code(code).message(message)
                .path(exchange.getRequest().getPath().value()).correlationId(correlationId).build();
        exchange.getResponse().setStatusCode(status);
        exchange.getResponse().getHeaders().setContentType(MediaType.APPLICATION_JSON);
        exchange.getResponse().getHeaders().set(CORRELATION_ID, correlationId);
        try {
            byte[] body = objectMapper.writeValueAsBytes(error);
            return exchange.getResponse().writeWith(Mono.just(exchange.getResponse().bufferFactory().wrap(body)));
        } catch (Exception serializationFailure) {
            return exchange.getResponse().setComplete();
        }
    }

    private String normalizeCorrelationId(String supplied) {
        if (supplied != null) {
            try { return UUID.fromString(supplied).toString(); }
            catch (IllegalArgumentException ignored) { /* Generate a safe response id. */ }
        }
        return UUID.randomUUID().toString();
    }
}
