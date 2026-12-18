package com.empresarial.auth.domain;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;
import com.empresarial.auth.domain.valueobject.AuthorizationCode;

class AuthorizationCodeTest {
    @Test void normalizesDeterministically() { assertEquals("USER_READ", AuthorizationCode.of(" user_read ").value()); }
    @Test void rejectsMalformedCodes() {
        assertAll(() -> assertThrows(IllegalArgumentException.class, () -> AuthorizationCode.of("_USER")),
                () -> assertThrows(IllegalArgumentException.class, () -> AuthorizationCode.of("USER__READ")),
                () -> assertThrows(IllegalArgumentException.class, () -> AuthorizationCode.of("USER READ")));
    }
}
