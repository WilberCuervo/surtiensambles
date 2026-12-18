package com.empresarial.auth.infrastructure.entrypoints.reactiveweb.exception;

import java.time.LocalDateTime;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.ServerWebInputException;
import org.springframework.web.bind.support.WebExchangeBindException;

import com.empresarial.auth.domain.exception.BusinessException;
import com.empresarial.auth.domain.exception.InvalidCredentialsException;
import com.empresarial.auth.domain.exception.InvalidRefreshTokenException;
import com.empresarial.auth.domain.exception.AuthorizationException;
import com.empresarial.auth.domain.exception.DuplicateIdentityException;
import com.empresarial.auth.domain.exception.IdentityNotFoundException;
import com.empresarial.auth.domain.exception.RolNoEncontradoException;
import com.empresarial.auth.domain.exception.UsuarioNoEncontradoException;
import com.empresarial.auth.domain.exception.UsuarioYaExisteException;

@RestControllerAdvice
public class GlobalExceptionHandler {
    private static final Logger LOGGER = LoggerFactory.getLogger(GlobalExceptionHandler.class);
    private static final String CORRELATION_ID_HEADER = "X-Correlation-Id";

    @ExceptionHandler({DuplicateIdentityException.class, UsuarioYaExisteException.class})
    public ResponseEntity<ApiError> handleDuplicateIdentity(Exception exception, ServerWebExchange exchange) {
        return buildError(HttpStatus.CONFLICT, "IDENTITY_ALREADY_EXISTS",
                "Username or email is already registered", exchange);
    }

    @ExceptionHandler({IdentityNotFoundException.class, UsuarioNoEncontradoException.class,
            RolNoEncontradoException.class})
    public ResponseEntity<ApiError> handleNotFound(BusinessException exception, ServerWebExchange exchange) {
        String message = exception instanceof RolNoEncontradoException
                ? exception.getMessage()
                : "User was not found";
        return buildError(HttpStatus.NOT_FOUND, exception.getCode(), message, exchange);
    }

    @ExceptionHandler(AuthorizationException.class)
    public ResponseEntity<ApiError> handleAuthorization(AuthorizationException exception, ServerWebExchange exchange) {
        String code = exception.getCode();
        HttpStatus status = code.endsWith("_NOT_FOUND") || "RELATION_NOT_FOUND".equals(code)
                ? HttpStatus.NOT_FOUND
                : code.endsWith("_ALREADY_EXISTS") || "RELATION_ALREADY_EXISTS".equals(code)
                        ? HttpStatus.CONFLICT : HttpStatus.BAD_REQUEST;
        return buildError(status, code, exception.getMessage(), exchange);
    }

    @ExceptionHandler(InvalidCredentialsException.class)
    public ResponseEntity<ApiError> handleInvalidCredentials(InvalidCredentialsException exception,
            ServerWebExchange exchange) {
        return buildError(HttpStatus.UNAUTHORIZED, "INVALID_CREDENTIALS",
                "Invalid username or password", exchange);
    }

    @ExceptionHandler(InvalidRefreshTokenException.class)
    public ResponseEntity<ApiError> handleInvalidRefreshToken(InvalidRefreshTokenException exception,
            ServerWebExchange exchange) {
        return buildError(HttpStatus.UNAUTHORIZED, "INVALID_REFRESH_TOKEN",
                "Refresh token is invalid", exchange);
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ApiError> handleAccessDenied(AccessDeniedException exception, ServerWebExchange exchange) {
        return buildError(HttpStatus.FORBIDDEN, "FORBIDDEN",
                "You are not authorized to access this resource", exchange);
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<ApiError> handleInvalidInput(IllegalArgumentException exception, ServerWebExchange exchange) {
        return buildError(HttpStatus.BAD_REQUEST, "INVALID_INPUT", "Request contains invalid values", exchange);
    }

    @ExceptionHandler({ServerWebInputException.class, WebExchangeBindException.class})
    public ResponseEntity<ApiError> handleRequestBinding(Exception exception, ServerWebExchange exchange) {
        return buildError(HttpStatus.BAD_REQUEST, "INVALID_INPUT", "Request contains invalid values", exchange);
    }

    @ExceptionHandler(BusinessException.class)
    public ResponseEntity<ApiError> handleBusiness(BusinessException exception, ServerWebExchange exchange) {
        return buildError(HttpStatus.BAD_REQUEST, exception.getCode(), exception.getMessage(), exchange);
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiError> handleException(Exception exception, ServerWebExchange exchange) {
        String correlationId = correlationId(exchange);
        LOGGER.error("Unexpected request failure. correlationId={}, exceptionType={}",
                correlationId, exception.getClass().getSimpleName());
        return buildError(HttpStatus.INTERNAL_SERVER_ERROR, "INTERNAL_ERROR",
                "An unexpected error occurred", exchange, correlationId);
    }

    private ResponseEntity<ApiError> buildError(HttpStatus status, String code, String message,
            ServerWebExchange exchange) {
        return buildError(status, code, message, exchange, correlationId(exchange));
    }

    private ResponseEntity<ApiError> buildError(HttpStatus status, String code, String message,
            ServerWebExchange exchange, String correlationId) {
        ApiError error = ApiError.builder()
                .timestamp(LocalDateTime.now())
                .status(status.value())
                .error(status.getReasonPhrase())
                .code(code)
                .message(message)
                .path(exchange.getRequest().getPath().value())
                .correlationId(correlationId)
                .build();
        return ResponseEntity.status(status).body(error);
    }

    private String correlationId(ServerWebExchange exchange) {
        String requestId = exchange.getRequest().getHeaders().getFirst(CORRELATION_ID_HEADER);
        if (requestId != null) {
            try {
                return UUID.fromString(requestId).toString();
            } catch (IllegalArgumentException ignored) {
                // Do not reflect arbitrary client input into the response or logs.
            }
        }
        return UUID.randomUUID().toString();
    }
}
