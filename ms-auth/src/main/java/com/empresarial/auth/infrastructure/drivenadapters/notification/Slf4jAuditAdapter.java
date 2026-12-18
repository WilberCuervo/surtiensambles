package com.empresarial.auth.infrastructure.drivenadapters.notification;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import com.empresarial.auth.application.port.out.AuditPort;
import reactor.core.publisher.Mono;

/** Metadata-only audit adapter. A durable audit sink can implement the same port later. */
@Component
public final class Slf4jAuditAdapter implements AuditPort {
    private static final Logger LOG=LoggerFactory.getLogger(Slf4jAuditAdapter.class);
    @Override public Mono<Void> record(String event, Long userId) {
        return Mono.fromRunnable(() -> LOG.info("security_event={} user_id={}", event, userId));
    }
}
