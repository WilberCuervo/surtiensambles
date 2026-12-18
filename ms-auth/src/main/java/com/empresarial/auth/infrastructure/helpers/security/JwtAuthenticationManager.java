package com.empresarial.auth.infrastructure.helpers.security;

import java.util.List;
import org.springframework.security.authentication.ReactiveAuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import com.empresarial.auth.application.port.out.AccessTokenVerifier;
import reactor.core.publisher.Mono;

public final class JwtAuthenticationManager implements ReactiveAuthenticationManager {
    private final AccessTokenVerifier verifier;
    public JwtAuthenticationManager(AccessTokenVerifier verifier) { this.verifier = verifier; }

    @Override
    public Mono<Authentication> authenticate(Authentication authentication) {
        Object rawCredentials = authentication.getCredentials();
        if (!(rawCredentials instanceof String token) || token.isBlank()) return Mono.empty();
        return verifier.verify(token)
                .map(verified -> {
                    List<GrantedAuthority> authorities = verified.permissions().stream()
                            .map(SimpleGrantedAuthority::new)
                            .map(GrantedAuthority.class::cast)
                            .toList();
                    return (Authentication) new UsernamePasswordAuthenticationToken(
                            verified.subject(), null, authorities);
                })
                .onErrorResume(invalid -> Mono.empty());
    }
}
