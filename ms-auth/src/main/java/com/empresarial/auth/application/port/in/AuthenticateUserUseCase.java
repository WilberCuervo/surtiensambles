package com.empresarial.auth.application.port.in;

import com.empresarial.auth.application.model.AuthenticationResult;
import reactor.core.publisher.Mono;

public interface AuthenticateUserUseCase {
    Mono<AuthenticationResult> authenticate(String username, String password);
}
