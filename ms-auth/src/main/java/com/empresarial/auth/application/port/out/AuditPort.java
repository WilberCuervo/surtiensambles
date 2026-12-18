package com.empresarial.auth.application.port.out;

import reactor.core.publisher.Mono;

/** Audits security event metadata only; callers must never pass credentials or tokens. */
public interface AuditPort {
    Mono<Void> record(String event, Long userId);
}
