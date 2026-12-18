package com.surtiensambles.gateway.config;

import org.springframework.cloud.gateway.config.HttpClientCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class HttpClientConfig {
    @Bean
    HttpClientCustomizer disableTransportRetry() {
        return client -> client.disableRetry(true);
    }
}
