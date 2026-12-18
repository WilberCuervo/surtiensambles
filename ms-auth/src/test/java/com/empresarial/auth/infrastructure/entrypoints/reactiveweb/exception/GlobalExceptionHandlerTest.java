package com.empresarial.auth.infrastructure.entrypoints.reactiveweb.exception;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import org.junit.jupiter.api.Test;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;

class GlobalExceptionHandlerTest {

    private final GlobalExceptionHandler handler = new GlobalExceptionHandler();

    @Test
    void unexpectedErrorsReturnNeutralResponseWithoutExceptionDetails() {
        String correlationId = "91432b1d-74c1-4517-87c7-8f7172ff72e0";
        var exchange = MockServerWebExchange.from(
                MockServerHttpRequest.get("/api/internal")
                        .header("X-Correlation-Id", correlationId)
                        .build());
        String internalMessage = "select * from credential; password hash unavailable";

        ResponseEntity<ApiError> response = handler.handleException(
                new IllegalStateException(internalMessage), exchange);

        assertEquals(500, response.getStatusCode().value());
        assertNotNull(response.getBody());
        assertEquals("INTERNAL_ERROR", response.getBody().getCode());
        assertEquals("An unexpected error occurred", response.getBody().getMessage());
        assertEquals(correlationId, response.getBody().getCorrelationId());
        assertFalse(response.getBody().getMessage().contains(internalMessage));
        assertFalse(response.getBody().getMessage().toLowerCase().contains("select"));
        assertFalse(response.getBody().getMessage().contains("IllegalStateException"));
    }
}
