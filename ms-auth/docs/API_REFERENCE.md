# Referencia API observada

Fuente: mappings de controllers. No se halló una especificación OpenAPI en el alcance listado. La cadena “autenticado” proviene de `SecurityConfig` (`anyExchange().authenticated()`); permisos de RBAC son los `@PreAuthorize` en cada método.

| Método y ruta | Acceso | Entrada → salida | Estado declarado |
|---|---|---|---|
| POST `/api/auth/register` | Pública | `UsuarioRequest` → `UsuarioResponse` | 201 |
| POST `/api/auth/login` | Pública | `LoginRequest` → `AuthResponse` | 200 |
| POST `/api/auth/refresh` | Pública | `RefreshRequest` → `AuthResponse` | 200 |
| POST `/api/auth/email/verification` | Pública | `EmailVerificationRequest` → vacío | 202 |
| POST `/api/auth/email/verification/confirm` | Pública | `EmailVerificationConfirmRequest` → `EmailVerificationResponse` | 200 |
| POST `/api/auth/mfa/verify` | Pública | `MfaVerifyRequest` → `AuthResponse` | 200 |
| POST `/api/auth/mfa/resend` | Pública | `MfaResendRequest` → vacío | 202 |
| POST `/api/auth/logout` | JWT | `RefreshRequest` → vacío | 204 |
| POST `/api/auth/logout-all` | JWT | sin body → vacío | 204 |
| GET `/api/auth/sessions` | JWT | — → `List<SessionView>` | 200 |
| DELETE `/api/auth/sessions/{sessionId}` | JWT | UUID → vacío | 204 |
| GET `/api/auth/profile` | JWT | — → `UsuarioResponse` | 200 |
| GET `/api/users/me` | JWT | — → `UsuarioResponse` | 200 |
| PUT `/api/users/me` | JWT | `UpdateUsuarioRequest` → `UsuarioResponse` | 200 |
| DELETE `/api/users/me` | JWT | — → vacío | 204 |
| POST `/api/auth/password/change` | JWT | `PasswordChangeRequest` → vacío | 204 |
| POST `/api/auth/password/recovery` | Pública | `PasswordRecoveryRequest` → `{message}` neutral | 200 |
| POST `/api/auth/password/reset` | Pública | `PasswordResetRequest` → vacío | 204 |
| POST `/api/roles` | `ROLE_MANAGE` | `RbacDtos.CreateRequest` → `RoleResponse` | 201 |
| GET `/api/roles`, `/{id}`, `/code/{code}` | `ROLE_READ` | — → `RoleResponse` / Flux | 200 |
| PUT `/api/roles/{id}` | `ROLE_MANAGE` | `RbacDtos.UpdateRequest` → `RoleResponse` | 200 |
| DELETE `/api/roles/{id}` | `ROLE_MANAGE` | — → `RoleResponse` (desactiva) | 200 |
| PUT/DELETE `/api/roles/{roleId}/permissions/{permissionId}` | `PERMISSION_MANAGE` | — → vacío | 204 |
| GET `/api/roles/{roleId}/permissions` | `PERMISSION_READ` | — → Flux de `PermissionResponse` | 200 |
| POST `/api/permissions` | `PERMISSION_MANAGE` | `RbacDtos.CreateRequest` → `PermissionResponse` | 201 |
| GET `/api/permissions`, `/{id}`, `/code/{code}` | `PERMISSION_READ` | — → `PermissionResponse` / Flux | 200 |
| PUT `/api/permissions/{id}` | `PERMISSION_MANAGE` | `RbacDtos.UpdateRequest` → `PermissionResponse` | 200 |
| DELETE `/api/permissions/{id}` | `PERMISSION_MANAGE` | — → `PermissionResponse` (desactiva) | 200 |
| PUT/DELETE `/api/users/{userId}/roles/{roleId}` | `USER_ROLE_MANAGE` | — → vacío | 204 |
| GET `/api/users/{userId}/roles` | `USER_READ` | — → Flux `RoleResponse` | 200 |
| GET `/api/users/{userId}/permissions` | `USER_READ` | — → Flux `PermissionResponse` | 200 |

`UsuarioRequest`, login/password/MFA/session DTO están en `infrastructure/entrypoints/reactiveweb/dto`. Consulte esos records/clases para campos y validaciones exactos; esta tabla evita inferir esquemas que podrían cambiar.

## Errores

`GlobalExceptionHandler` genera `ApiError(timestamp,status,error,code,message,path,correlationId)`. Mapeos observados: credenciales/token inválidos 401; acceso denegado 403; duplicado 409; no encontrado 404; entrada/binding 400; excepción no controlada 500 con mensaje genérico. Validación de códigos de RBAC puede responder 400/404/409 según el código. Los errores de autenticación/autorización del filtro usan `SecurityErrorWriter`; confirmar su payload exacto antes de prometer uniformidad.
