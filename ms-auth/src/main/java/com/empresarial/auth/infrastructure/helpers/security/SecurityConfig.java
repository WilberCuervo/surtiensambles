package com.empresarial.auth.infrastructure.helpers.security;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.method.configuration.EnableReactiveMethodSecurity;
import org.springframework.security.config.web.server.ServerHttpSecurity;
import org.springframework.security.web.server.SecurityWebFilterChain;
import com.empresarial.auth.application.port.out.AccessTokenVerifier;

@Configuration
@EnableReactiveMethodSecurity
public class SecurityConfig {
    @Bean
    JwtAuthenticationManager jwtAuthenticationManager(AccessTokenVerifier verifier) {
        return new JwtAuthenticationManager(verifier);
    }

    @Bean
    JwtSecurityContextRepository jwtSecurityContextRepository(JwtAuthenticationManager manager) {
        return new JwtSecurityContextRepository(manager);
    }

    @Bean
    SecurityWebFilterChain springSecurityFilterChain(ServerHttpSecurity http,
            JwtSecurityContextRepository contextRepository, SecurityErrorWriter securityErrorWriter) {
        return http
                .csrf(ServerHttpSecurity.CsrfSpec::disable)
                .httpBasic(ServerHttpSecurity.HttpBasicSpec::disable)
                .formLogin(ServerHttpSecurity.FormLoginSpec::disable)
                .securityContextRepository(contextRepository)
                .exceptionHandling(errors -> errors
                        .authenticationEntryPoint(securityErrorWriter::unauthorized)
                        .accessDeniedHandler(securityErrorWriter::forbidden))
                .authorizeExchange(exchanges -> exchanges
                        .pathMatchers(HttpMethod.POST, "/api/auth/register", "/api/auth/login", "/api/auth/refresh",
                                "/api/auth/password/recovery", "/api/auth/password/reset",
                                "/api/auth/email/verification", "/api/auth/email/verification/confirm",
                                "/api/auth/mfa/verify", "/api/auth/mfa/resend").permitAll()
                        .anyExchange().authenticated())
                .build();
    }
}
