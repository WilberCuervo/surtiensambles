package com.surtiensambles.gateway.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.reactive.EnableWebFluxSecurity;
import org.springframework.security.config.web.server.ServerHttpSecurity;
import org.springframework.security.oauth2.jwt.ReactiveJwtDecoder;
import org.springframework.security.web.server.SecurityWebFilterChain;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.reactive.CorsConfigurationSource;

@Configuration
@EnableWebFluxSecurity
public class SecurityConfig {

    private final CorsConfigurationSource corsConfigurationSource;
    private final CorsConfiguration corsConfiguration;

    public SecurityConfig(CorsConfigurationSource corsConfigurationSource,
                          CorsConfiguration corsConfiguration) {
        this.corsConfigurationSource = corsConfigurationSource;
        this.corsConfiguration = corsConfiguration;
    }

    @Bean
    public SecurityWebFilterChain springSecurityFilterChain(ServerHttpSecurity http,
                                                            ReactiveJwtDecoder reactiveJwtDecoder) {

        http
            .csrf(csrf -> csrf.disable())
            .cors(cors -> cors.configurationSource(corsConfigurationSource))
            .exceptionHandling(ex -> ex
                .authenticationEntryPoint(
                    new CorsAwareAuthenticationEntryPoint(corsConfiguration)
                )
            )
            .authorizeExchange(exchanges -> exchanges
                .pathMatchers(HttpMethod.OPTIONS, "/**").permitAll()
                .pathMatchers("/actuator/**", "/health", "/info", "/fallback/**").permitAll()
                .pathMatchers("/v1/auth/**").permitAll()
                .pathMatchers(HttpMethod.POST,
                    "/api/auth/register",
                    "/api/auth/login",
                    "/api/auth/refresh",
                    "/api/auth/password/recovery",
                    "/api/auth/password/reset",
                    "/api/auth/email/verification",
                    "/api/auth/email/verification/confirm",
                    "/api/auth/mfa/verify",
                    "/api/auth/mfa/resend").permitAll()
                .pathMatchers("/api/**").authenticated()
                .anyExchange().authenticated()
            )
            .oauth2ResourceServer(oauth2 -> oauth2.jwt(jwt -> jwt.jwtDecoder(reactiveJwtDecoder)));

        return http.build();
    }
}
