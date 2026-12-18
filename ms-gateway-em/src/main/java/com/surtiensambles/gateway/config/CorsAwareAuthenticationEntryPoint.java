package com.surtiensambles.gateway.config;

import org.springframework.http.HttpStatus;
import org.springframework.http.server.reactive.ServerHttpResponse;
import org.springframework.security.web.server.ServerAuthenticationEntryPoint;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;
import org.springframework.web.cors.CorsConfiguration;

import java.util.List;

/**
 * AuthenticationEntryPoint que añade headers CORS a la respuesta 401.
 * Lee valores fijos desde la configuración CORS aplicada en CorsConfig.
 */
public class CorsAwareAuthenticationEntryPoint implements ServerAuthenticationEntryPoint {

    private final CorsConfiguration corsConfig;

    public CorsAwareAuthenticationEntryPoint(CorsConfiguration corsConfig) {
        this.corsConfig = corsConfig;
    }

    @Override
    public Mono<Void> commence(ServerWebExchange exchange, org.springframework.security.core.AuthenticationException ex) {
        ServerHttpResponse response = exchange.getResponse();
        response.setStatusCode(HttpStatus.UNAUTHORIZED);

        // Añadimos los headers CORS basados en corsConfig
        List<String> allowedOrigins = corsConfig.getAllowedOrigins();
        String origin = (allowedOrigins != null && !allowedOrigins.isEmpty()) ? allowedOrigins.get(0) : "*";
        response.getHeaders().add("Access-Control-Allow-Origin", origin); // no usar "*" si allowCredentials=true
        response.getHeaders().add("Access-Control-Allow-Credentials", String.valueOf(corsConfig.getAllowCredentials()));
        response.getHeaders().add("Access-Control-Allow-Methods", String.join(",", corsConfig.getAllowedMethods()));
        response.getHeaders().add("Access-Control-Allow-Headers", String.join(",", corsConfig.getAllowedHeaders()));
        // Expone headers al cliente si los definiste
        if (corsConfig.getExposedHeaders() != null && !corsConfig.getExposedHeaders().isEmpty()) {
            response.getHeaders().add("Access-Control-Expose-Headers", String.join(",", corsConfig.getExposedHeaders()));
        }

        // Opcional: payload de error
        byte[] bytes = ("{\"error\":\"UNAUTHORIZED\",\"message\":\"" + ex.getMessage() + "\"}").getBytes();
        response.getHeaders().add("Content-Type", "application/json");
        return response.writeWith(Mono.just(response.bufferFactory().wrap(bytes)));
    }
}
