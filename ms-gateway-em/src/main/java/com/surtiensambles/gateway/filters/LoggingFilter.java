package com.surtiensambles.gateway.filters;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.Ordered;
import org.springframework.stereotype.Component;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.route.Route;
import org.springframework.cloud.gateway.support.ServerWebExchangeUtils;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

@Component
public class LoggingFilter implements GlobalFilter, Ordered {

    private static final Logger log = LoggerFactory.getLogger(LoggingFilter.class);

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        long start = System.currentTimeMillis();
        Route route = exchange.getAttribute(ServerWebExchangeUtils.GATEWAY_ROUTE_ATTR);
        String routeId = route == null ? "unknown" : route.getId();

        // getMethod puede ser null, por eso protegemos la llamada
        String method = exchange.getRequest().getMethod() != null
                ? exchange.getRequest().getMethod().name()
                : "UNKNOWN";

        return chain.filter(exchange).doFinally(signal -> {
            long elapsed = System.currentTimeMillis() - start;
            Integer status = null;
            try {
                if (exchange.getResponse().getStatusCode() != null) {
                    status = exchange.getResponse().getStatusCode().value();
                }
            } catch (Exception ignored) { }

            if (status != null) {
                log.info("[Gateway] {} {} -> {} ms (status: {})", method, routeId, elapsed, status);
            } else {
                log.info("[Gateway] {} {} -> {} ms", method, routeId, elapsed);
            }
        });
    }

    @Override
    public int getOrder() {
        return -1; // ejecutar antes que filtros con order 0
    }
}
