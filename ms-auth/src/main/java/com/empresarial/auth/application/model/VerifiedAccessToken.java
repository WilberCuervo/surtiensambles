package com.empresarial.auth.application.model;

import java.util.List;

public record VerifiedAccessToken(String subject, List<String> permissions) {
    public VerifiedAccessToken { permissions = List.copyOf(permissions); }
}
