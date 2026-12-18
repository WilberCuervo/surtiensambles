# Diagnóstico de `ms-auth`

**Fase:** 0 — lectura estática del árbol de trabajo actual  
**Estado:** COMPLETADA; conectividad y pruebas reales PENDIENTES.

## Evidencia y estado del árbol

`ms-auth` comparte el repositorio Git raíz con el frontend, en la rama `main`; no es un repositorio independiente. En el estado inicial había una refactorización amplia, con archivos modificados, eliminados y no rastreados en sus capas de aplicación, dominio e infraestructura. No se editó ningún archivo de `ms-auth`.

Los contratos de este documento se extraen de controladores, DTO, `SecurityConfig`, `JwtService`, servicios y pruebas presentes en el árbol actual. No se infieren desde nombres históricos del proyecto ni desde el frontend legado. Existen documentos internos útiles (`docs/API_REFERENCE.md`, `SECURITY.md`, `SESSIONS_REFRESH_TOKENS.md`, entre otros), pero el código actual prevalece ante cualquier diferencia.

## Implementación observada

| Área | Hallazgo |
|---|---|
| Plataforma | Java 21, Spring Boot 3.5.14, WebFlux/Reactor, R2DBC, PostgreSQL, Flyway, Spring Security y arquitectura hexagonal. |
| Puerto | `server.port: 8081` en `application.yaml` y `application-docker.yaml`. |
| Persistencia | Migraciones V1–V6: identidad/credenciales, RBAC, sesiones y refresh, recuperación de contraseña, MFA/verificación de correo y protección de intentos. |
| Acceso | `SecurityConfig` permite públicamente registro, login, refresh, recuperación/reset de clave, verificación de correo y MFA. Todo lo demás exige JWT Bearer; RBAC añade `@PreAuthorize` por permiso. |
| JWT | RS256 obligatorio, RSA mínimo de 2048 bits; valida firma, `iss`, `aud`, `iat`, `exp`, `jti`, `sub` numérico y claim `permissions`. TTL máximo configurable: 900 segundos. |
| Sesión | Login crea sesión y refresh token opaco. Solo se persiste el hash SHA-256 del refresh. La rotación es transaccional y el reuso detectado revoca la familia. |
| Cuenta | Login devuelve error genérico de credenciales inválidas para inexistente, inactivo, bloqueado o contraseña errónea. La protección de cuenta es configurable; valores por defecto: cinco fallos y bloqueo de 900 s. |
| MFA | Desactivado por defecto (`MFA_ENABLED=false`). Si se activa, login devuelve un `challengeId` sin tokens y el OTP de seis dígitos se verifica en un segundo paso. Requiere SMTP y `OTP_PEPPER` de al menos 32 caracteres. |
| Recuperación | Existen endpoints y tokens de un solo uso, pero el adaptador actual de notificación de recuperación no está disponible; el flujo no está listo extremo a extremo. |

## Contratos de identidad importantes

El request de login real es `{ "username", "password" }`. La respuesta `AuthResponse` real contiene:

```text
token, tokenType, expiresAt, expiresInSeconds,
refreshToken, refreshExpiresAt, sessionId, challengeId, mfaRequired
```

No usa `jwt`, `status`, `message`, `tempToken` ni cookies de refresh. En MFA activo, tras validar usuario/contraseña, `mfaRequired` es `true`, `challengeId` tiene UUID y no se entregan access/refresh tokens. `POST /api/auth/mfa/verify` recibe `{ challengeId, code }` y recién entrega el par de tokens.

El JWT no contiene `username`, roles ni `authorities`. Sus claims documentados por el emisor son `iss`, `aud`, `sub` (id de usuario), `iat`, `exp`, `jti` y `permissions` (arreglo de códigos). Para nombre, correo y estado se debe usar un endpoint de perfil autenticado.

`GET /api/users/me` y `GET /api/auth/profile` producen `UsuarioResponse`: `id`, `username`, `email`, `status`, `emailVerifiedAt`, `createdAt`, `updatedAt`. Ninguno devuelve roles o permisos. Estos se obtienen sólo mediante el claim o los endpoints RBAC protegidos.

## Seguridad, errores y operación

Los errores de dominio y validación se serializan como `ApiError(timestamp, status, error, code, message, path, correlationId)`. Se observan 400, 401, 403, 404, 409 y 500 con mensajes neutrales en los casos sensibles. El filtro de Spring Security usa la misma forma de payload para 401/403, aunque debe verificarse contra una instancia real antes de prometer uniformidad de cabeceras.

No se identificó configuración `CorsConfiguration`, `@CrossOrigin`, OpenAPI ni Swagger en el código. El actuator está presente por dependencia, pero la regla `anyExchange().authenticated()` lo protege: `/actuator/health` no es público. El servicio no estaba escuchando en `localhost:8081` al ejecutar la comprobación de Fase 0, por lo que no fue posible probar CORS, health ni contratos HTTP contra una instancia real.

## Compatibilidad con el MVP Angular

La API permite el MVP de login, MFA opcional, perfil, refresh rotatorio, logout y sesiones, pero el frontend debe enviar el refresh token en JSON para refresh/logout. Dado que el backend lo devuelve en JSON y no emite una cookie HttpOnly, un frontend puro no puede conservarlo entre recargas sin exponerlo a JavaScript. La recomendación inicial es mantener access y refresh **sólo en memoria**: reduce persistencia ante XSS, pero una recarga termina la sesión. Persistirlos en `localStorage` o `sessionStorage` no se considera seguro y no se adoptará sin decisión explícita de riesgo.

Los endpoints administrativos de usuarios, roles y permisos existen, pero no forman parte del dashboard MVP y no deben exponerse en navegación inicial sin requisitos de negocio y permisos verificados.
