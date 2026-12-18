# Integración con ms-auth

## Base confirmada

Angular consume `http://localhost:8080/api/auth` a través de Gateway. `ms-auth` escucha en 8081 dentro de la red de servicios y Gateway aplica CORS para los orígenes Angular explícitos. El laboratorio G4 verifica esta arquitectura con servicios reales y PostgreSQL aislado. Consultar [operación y pruebas G4](SECURITY_E2E_G4.md).

## Contrato consumido por el MVP

| Operación | Método y ruta relativa | Entrada | Resultado esperado |
| --- | --- | --- | --- |
| Login | `POST /login` | `username`, `password` | `AuthResponse`; tokens o desafío MFA |
| Verificar MFA | `POST /mfa/verify` | `challengeId`, `code` | `AuthResponse` con tokens |
| Reenviar MFA | `POST /mfa/resend` | `challengeId` | `202 No Content` |
| Renovar | `POST /refresh` | `refreshToken` | `AuthResponse` con par rotado |
| Cerrar sesión | `POST /logout` | `refreshToken`; Bearer | `204 No Content` |
| Perfil | `GET /api/users/me` (relativa a Gateway) | Bearer | `UsuarioResponse` |

`AuthResponse` contiene `token`, `tokenType`, `expiresAt`, `expiresInSeconds`, `refreshToken`, `refreshExpiresAt`, `sessionId`; durante login MFA también puede contener `challengeId` y `mfaRequired`. Login, MFA y refresh son públicos; logout y profile requieren Bearer. Errores manejables incluyen 400 de validación, 401 de credenciales/token/refresh inválido y 403 de autorización.

MFA está desactivado por defecto en la configuración observada. La pantalla sólo se presenta cuando el servidor señala `mfaRequired` y entrega un `challengeId`; no depende de textos de respuesta.

El layout privado utiliza la misma renovación coordinada que el interceptor y los guards al expirar el access token, mientras exista una sesión renovable. Ante rechazo o resultado de refresh indeterminado solicita nueva autenticación. Los tokens viven en memoria; la recarga completa del navegador exige login posterior. La revocación afecta inmediatamente al refresh token, mientras que un JWT ya emitido conserva la ventana residual hasta `exp`.

## No incluido aún

El backend expone recuperación y restablecimiento de contraseña, pero la entrega de correo está configurada para fallar cerrada si no existe un proveedor. No se publica una interfaz de recuperación engañosa en este MVP.
