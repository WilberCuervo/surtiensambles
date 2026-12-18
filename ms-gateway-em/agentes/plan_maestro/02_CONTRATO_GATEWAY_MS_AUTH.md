# Compatibilidad contractual: Gateway y `ms-auth`

**Fase:** G0 — evidencia de código.  
**Ejecución:** NO VERIFICADA; 8081 no tenía listener.

## Contrato real observado de `ms-auth`

| Área | Hecho comprobado |
|---|---|
| Base / puerto | `/api`, puerto 8081. |
| Login | `POST /api/auth/login`, request `username`, `password`; devuelve `AuthResponse`. |
| MFA | `POST /api/auth/mfa/verify` recibe `challengeId` UUID y `code`; reenvío por `/api/auth/mfa/resend`. |
| Refresh | `POST /api/auth/refresh`, body `{ refreshToken }`; devuelve nuevo par mediante `AuthResponse`. |
| Logout | `POST /api/auth/logout` requiere Bearer JWT y `{ refreshToken }`; `logout-all` requiere JWT. |
| Perfil | `GET /api/auth/profile` y `GET /api/users/me` requieren Bearer JWT. |
| Password | Cambio autenticado; recuperación/reset públicos, pero entrega de recuperación no está operativa extremo a extremo. |
| Firma | RS256 obligatorio. Clave privada externa PKCS#8 DER Base64 sólo en `ms-auth`; verificación mediante pública X.509 DER Base64. |
| Claims | `iss`, `aud`, `sub`, `iat`, `exp`, `jti`, `permissions` como arreglo. Sin `roles`, `authorities` ni nombre de usuario. |
| CORS | No identificado en el código inspeccionado de `ms-auth`. |

`AuthResponse` contiene `token`, `tokenType`, expiraciones, `refreshToken`, `sessionId`, `challengeId` y `mfaRequired`. Con MFA, login devuelve desafío sin tokens hasta la verificación OTP.

## Incompatibilidades comprobadas

| Aspecto | Gateway actual | `ms-auth` | Consecuencia |
|---|---|---|---|
| JWT | HMAC-SHA256 con secreto compartido. | RS256 con par RSA. | No valida tokens reales. |
| Material criptográfico | Configuración simétrica heredada; se detectó valor fijo sin reproducirlo. | Clave privada exclusiva de `ms-auth`; pública externa al Gateway. | No copiar claves privadas ni usar HMAC. |
| Routing | Sin `/api/auth/**`; `/v1/**` va a `ms-security-em`. | Auth bajo `/api/auth/**`, perfil también `/api/users/me`. | No existe integración Gateway → `ms-auth`. |
| Público/protegido | Sólo `/v1/auth/**` es público y `/api/**` exige JWT. | Login, refresh, MFA, recuperación/reset y verificación son públicos; logout/perfil requieren JWT. | El Gateway bloquearía endpoints públicos reales. |
| Claims | Lee `authorities` y `roles`; envía `X-Authorities`. | Emite `permissions`. | Pierde permisos reales y propaga un modelo inválido. |

## Tratamiento requerido para `permissions`

El Gateway sólo podrá usar claims después de validar criptográficamente RS256, algoritmo permitido, issuer, audience y temporalidad. Una vez validado, puede leer `sub` y el arreglo `permissions`.

No se deben inventar roles ni convertir permisos en autoridades de negocio sin contrato downstream explícito. Si se define propagación futura, deben removerse incondicionalmente `X-User-Id`, `X-Authorities` y cualquier identidad enviada por cliente, incluso en rutas públicas, y reconstruirse sólo a partir de JWT validado. La autorización final sigue siendo responsabilidad del microservicio propietario.

## Decisiones necesarias en G2

| Grupo | Decisión |
|---|---|
| Público | Allowlist exacta de login, registro, refresh, MFA, recuperación/reset y verificación que realmente se expondrán. |
| Protegido | JWT obligatorio para logout, sesiones, perfil, `/api/users/me` y cambio de password. |
| RBAC | No exponer endpoints administrativos sin consumidor y permisos comprobados. |
| Configuración | URL/hostname, clave pública, issuer y audience por entorno, entregados por mecanismo seguro. |
