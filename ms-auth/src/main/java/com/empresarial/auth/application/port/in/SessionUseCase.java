package com.empresarial.auth.application.port.in;

import java.util.List;
import java.util.UUID;

import com.empresarial.auth.application.model.SessionTokenResult;
import com.empresarial.auth.application.model.SessionView;
import reactor.core.publisher.Mono;

public interface SessionUseCase {
    Mono<SessionTokenResult> createForLogin(Long userId, List<String> permissionCodes);
    Mono<SessionTokenResult> refresh(String refreshToken);
    Mono<Void> logout(String refreshToken, Long authenticatedUserId);
    Mono<List<SessionView>> listSessions(Long authenticatedUserId);
    Mono<Void> revokeSession(UUID sessionId, Long authenticatedUserId);
    Mono<Void> revokeAll(Long authenticatedUserId);
}
