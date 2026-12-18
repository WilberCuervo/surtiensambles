# Integración con ms-auth

## Base confirmada

La configuración actual de `ms-auth` expone HTTP en el puerto `8081` y el controlador de autenticación tiene prefijo `/api/auth`. Por tanto, el ambiente directo usa `http://localhost:8081/api/auth`.

No se encontró una política CORS en `ms-auth`. Por ello, la integración desde un navegador en un origen Angular distinto no puede considerarse validada hasta que el backend incorpore una lista explícita de orígenes, métodos y encabezados permitidos. Esta implementación no modifica el backend.

## Contrato consumido por el MVP

| Operación | Método y ruta relativa | Entrada | Resultado esperado |
| --- | --- | --- | --- |
| Login | `POST /login` | `username`, `password` | `AuthResponse`; tokens o desafío MFA |
| Verificar MFA | `POST /mfa/verify` | `challengeId`, `code` | `AuthResponse` con tokens |
| Reenviar MFA | `POST /mfa/resend` | `challengeId` | `202 No Content` |
| Renovar | `POST /refresh` | `refreshToken` | `AuthResponse` con par rotado |
| Cerrar sesión | `POST /logout` | `refreshToken`; Bearer | `204 No Content` |
| Perfil | `GET /profile` | Bearer | `UsuarioResponse` |

`AuthResponse` contiene `token`, `tokenType`, `expiresAt`, `expiresInSeconds`, `refreshToken`, `refreshExpiresAt`, `sessionId`; durante login MFA también puede contener `challengeId` y `mfaRequired`. Login, MFA y refresh son públicos; logout y profile requieren Bearer. Errores manejables incluyen 400 de validación, 401 de credenciales/token/refresh inválido y 403 de autorización.

MFA está desactivado por defecto en la configuración observada. La pantalla sólo se presenta cuando el servidor señala `mfaRequired` y entrega un `challengeId`; no depende de textos de respuesta.

## No incluido aún

El backend expone recuperación y restablecimiento de contraseña, pero la entrega de correo está configurada para fallar cerrada si no existe un proveedor. No se publica una interfaz de recuperación engañosa en este MVP.
