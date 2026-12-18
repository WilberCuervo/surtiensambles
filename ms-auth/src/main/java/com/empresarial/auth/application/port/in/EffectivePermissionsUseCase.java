package com.empresarial.auth.application.port.in;

import com.empresarial.auth.domain.model.Permiso;
import reactor.core.publisher.Flux;

/** Queries the current RBAC-derived permissions for an identity. */
public interface EffectivePermissionsUseCase {
    Flux<Permiso> effectivePermissions(Long userId);
}
