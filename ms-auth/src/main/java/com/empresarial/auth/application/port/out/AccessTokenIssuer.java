package com.empresarial.auth.application.port.out;

import java.util.List;
import com.empresarial.auth.application.model.IssuedAccessToken;

public interface AccessTokenIssuer {
    IssuedAccessToken issue(Long userId, List<String> permissionCodes);
}
