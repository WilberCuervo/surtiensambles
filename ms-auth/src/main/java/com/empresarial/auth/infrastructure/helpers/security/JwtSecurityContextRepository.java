package com.empresarial.auth.infrastructure.helpers.security;

import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextImpl;
import org.springframework.security.web.server.context.ServerSecurityContextRepository;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

public final class JwtSecurityContextRepository implements ServerSecurityContextRepository {
    private final JwtAuthenticationManager authenticationManager;
    public JwtSecurityContextRepository(JwtAuthenticationManager authenticationManager) { this.authenticationManager = authenticationManager; }
    @Override public Mono<Void> save(ServerWebExchange exchange, SecurityContext context) { return Mono.empty(); }
    @Override public Mono<SecurityContext> load(ServerWebExchange exchange) {
        String header = exchange.getRequest().getHeaders().getFirst(HttpHeaders.AUTHORIZATION);
        if (header == null || !header.startsWith("Bearer ") || header.length() <= 7) return Mono.empty();
        String token = header.substring(7).trim();
        if (token.isEmpty()) return Mono.empty();
        return authenticationManager.authenticate(new UsernamePasswordAuthenticationToken(null, token))
                .map(SecurityContextImpl::new);
    }
}
