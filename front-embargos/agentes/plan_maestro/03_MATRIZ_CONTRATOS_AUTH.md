# Matriz de contratos reales de `ms-auth`

**Fuente de verificación:** mappings de controladores, DTO, `SecurityConfig`, `@PreAuthorize`, servicios y pruebas del árbol actual de `ms-auth`.  
**Ejecución contra servidor:** no verificada; `localhost:8081` no tenía listener durante Fase 0.  
**Convención de error:** salvo respuestas de seguridad del filtro, `ApiError` contiene `timestamp`, `status`, `error`, `code`, `message`, `path`, `correlationId`.

## Contratos del MVP de autenticación

| Método y ruta exacta | Autenticación | Request | Respuesta / estado | Errores relevantes | Uso Angular | Verificación |
|---|---|---|---|---|---|---|
| POST `/api/auth/login` | Pública | `LoginRequest`: `username` no vacío, máx. 100; `password` no vacío | `AuthResponse`, 200. Sin MFA: access + refresh. Con MFA: `mfaRequired=true`, `challengeId`, sin tokens. | 400 `INVALID_INPUT`; 401 `INVALID_CREDENTIALS` | Login | Código estático |
| POST `/api/auth/mfa/verify` | Pública | `MfaVerifyRequest`: `challengeId` UUID, `code` no vacío; el servicio exige seis dígitos | `AuthResponse`, 200 | 400; 401 credenciales/OTP inválidos | OTP, sólo si login indica MFA | Código estático |
| POST `/api/auth/mfa/resend` | Pública | `MfaResendRequest`: `challengeId` UUID | vacío, 202 | 400; fallas de entrega/configuración | Reenvío OTP opcional | Código estático |
| POST `/api/auth/refresh` | Pública; acredita por posesión del refresh | `RefreshRequest`: `refreshToken` no vacío, máx. 512 | `AuthResponse` nuevo, 200; rota ambos tokens | 400; 401 `INVALID_REFRESH_TOKEN` | Renovación coordinada | Código estático y prueba WebTestClient |
| POST `/api/auth/logout` | Bearer JWT válido | `RefreshRequest` | vacío, 204; revoca sólo la sesión del sujeto autenticado | 400; 401 JWT ausente/inválido | Cierre de sesión | Código estático |
| POST `/api/auth/logout-all` | Bearer JWT válido | Sin body | vacío, 204 | 401 | Fuera del MVP inicial | Código estático |
| GET `/api/auth/profile` | Bearer JWT válido | — | `UsuarioResponse`, 200 | 401; 404 si usuario no existe | Perfil, alternativa a `/api/users/me` | Código estático |
| GET `/api/users/me` | Bearer JWT válido | — | `UsuarioResponse`, 200 | 401; 404 | Perfil elegido para MVP | Código estático y prueba WebTestClient |
| GET `/api/auth/sessions` | Bearer JWT válido | — | arreglo de `SessionView`, 200 | 401 | Futuro: gestión de sesiones | Código estático |
| DELETE `/api/auth/sessions/{sessionId}` | Bearer JWT válido | UUID de ruta | vacío, 204 | 401 | Fuera del MVP inicial | Código estático |

`AuthResponse` = `token`, `tokenType`, `expiresAt`, `expiresInSeconds`, `refreshToken`, `refreshExpiresAt`, `sessionId`, `challengeId`, `mfaRequired`.

`UsuarioResponse` = `id`, `username`, `email`, `status`, `emailVerifiedAt`, `createdAt`, `updatedAt`.

## Contratos públicos complementarios

| Método y ruta exacta | Autenticación | Request | Respuesta / estado | Uso Angular | Verificación |
|---|---|---|---|---|---|
| POST `/api/auth/register` | Pública | `UsuarioRequest`: `username` no vacío, máx. 100; `email` válido, máx. 254; `password` no vacío | `UsuarioResponse`, 201 | No mostrar hasta definir alta de usuarios y verificación | Código estático |
| POST `/api/auth/email/verification` | Pública | `email` no vacío y válido | vacío, 202 | Fuera del MVP salvo decisión de registro | Código estático |
| POST `/api/auth/email/verification/confirm` | Pública | `token` no vacío | `{ verified: boolean }`, 200 | Fuera del MVP | Código estático |
| POST `/api/auth/password/change` | Bearer JWT válido | `currentPassword`, `newPassword`, ambos no vacíos | vacío, 204 | Posterior; requiere UI y prueba real | Código estático |
| POST `/api/auth/password/recovery` | Pública | `email` válido | `{ message }`, 200, mensaje neutral | No implementar como funcional: entrega de reset no disponible | Código estático |
| POST `/api/auth/password/reset` | Pública | `token`, `newPassword`, ambos no vacíos | vacío, 204 | Bloqueado por entrega de reset | Código estático |
| PUT `/api/users/me` | Bearer JWT válido | `username` no vacío máx. 100, `email` válido máx. 254 | `UsuarioResponse`, 200 | Fuera del MVP | Código estático |
| DELETE `/api/users/me` | Bearer JWT válido | — | vacío, 204 | Fuera del MVP | Código estático |

## Contratos RBAC administrativos (no exponer inicialmente)

| Método y ruta exacta | Permiso Bearer requerido | Request / respuesta | Estado | Verificación |
|---|---|---|---|---|
| POST `/api/roles` | `ROLE_MANAGE` | `CreateRequest(code,nombre,descripcion)` → `RoleResponse` | 201 | Código estático |
| GET `/api/roles`, `/api/roles/{id}`, `/api/roles/code/{code}` | `ROLE_READ` | — → uno o varios `RoleResponse` | 200 | Código estático |
| PUT `/api/roles/{id}` | `ROLE_MANAGE` | `UpdateRequest(nombre,descripcion,activo)` → `RoleResponse` | 200 | Código estático |
| DELETE `/api/roles/{id}` | `ROLE_MANAGE` | — → `RoleResponse` (desactivación) | 200 | Código estático |
| PUT o DELETE `/api/roles/{roleId}/permissions/{permissionId}` | `PERMISSION_MANAGE` | — → vacío | 204 | Código estático |
| GET `/api/roles/{roleId}/permissions` | `PERMISSION_READ` | — → `PermissionResponse[]` | 200 | Código estático |
| POST `/api/permissions` | `PERMISSION_MANAGE` | `CreateRequest` → `PermissionResponse` | 201 | Código estático |
| GET `/api/permissions`, `/api/permissions/{id}`, `/api/permissions/code/{code}` | `PERMISSION_READ` | — → uno o varios `PermissionResponse` | 200 | Código estático |
| PUT `/api/permissions/{id}` / DELETE `/api/permissions/{id}` | `PERMISSION_MANAGE` | `UpdateRequest` → `PermissionResponse`; delete desactiva | 200 | Código estático |
| PUT o DELETE `/api/users/{userId}/roles/{roleId}` | `USER_ROLE_MANAGE` | — → vacío | 204 | Código estático |
| GET `/api/users/{userId}/roles` / `/api/users/{userId}/permissions` | `USER_READ` | — → `RoleResponse[]` / `PermissionResponse[]` | 200 | Código estático |

`CreateRequest`: `code` no vacío máx. 100, `nombre` no vacío máx. 150, `descripcion` opcional máx. 500. `UpdateRequest`: `nombre` no vacío máx. 150, `descripcion` opcional máx. 500 y `activo` booleano. Las respuestas role/permission contienen `id`, `code`, `nombre`, `descripcion`, `activo`, `createdAt`, `updatedAt`.

## Claims y cabeceras

- Toda ruta marcada Bearer requiere `Authorization: Bearer <token>`.
- El access token RS256 contiene `iss`, `aud`, `sub` (id), `iat`, `exp`, `jti` y `permissions` como arreglo. No contiene `username`, roles ni `authorities`.
- En frontend, los permisos sólo sirven para visibilidad de UI; cada operación continúa autorizada por `ms-auth` u otro backend.
- `X-Correlation-Id` acepta UUID; el servidor genera uno seguro cuando no se provee.
- No se observaron cookies `Set-Cookie` ni contrato de refresh por cookie. `withCredentials` no reemplaza el `refreshToken` requerido en el body.
