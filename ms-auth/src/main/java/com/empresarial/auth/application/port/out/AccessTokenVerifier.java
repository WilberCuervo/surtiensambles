package com.empresarial.auth.application.port.out;

import com.empresarial.auth.application.model.VerifiedAccessToken;
import reactor.core.publisher.Mono;

public interface AccessTokenVerifier {
    Mono<VerifiedAccessToken> verify(String token);
}
