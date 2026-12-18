package com.empresarial.auth.infrastructure.drivenadapters.postgres.adapter;

import org.springframework.stereotype.Component;
import org.springframework.transaction.reactive.TransactionalOperator;

import com.empresarial.auth.application.port.out.TransactionRunner;

import reactor.core.publisher.Mono;

@Component
public class R2dbcTransactionRunner implements TransactionRunner {
    private final TransactionalOperator operator;

    public R2dbcTransactionRunner(TransactionalOperator operator) {
        this.operator = operator;
    }

    @Override
    public <T> Mono<T> inTransaction(Mono<T> operation) {
        return operator.transactional(operation);
    }
}
