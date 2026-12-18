package com.empresarial.auth.application.port.out;

public interface RefreshTokenCrypto {
    String generate();
    String hash(String token);
}
