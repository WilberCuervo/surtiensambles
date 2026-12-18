package com.empresarial.auth.application.port.out;

import reactor.core.publisher.Mono;

/** Executes a reactive application operation within a transaction. */
public interface TransactionRunner {
    <T> Mono<T> inTransaction(Mono<T> operation);
}
