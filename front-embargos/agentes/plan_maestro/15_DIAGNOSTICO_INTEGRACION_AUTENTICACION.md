# Fase 3.1 — Diagnóstico de integración de autenticación

**Alcance:** contratos estáticos vigentes entre Angular, `ms-gateway-em` y `ms-auth`, inspeccionados sin ejecutar pruebas ni servicios. Este documento no expone valores de configuración sensible.

## 1. Topología y ejecución local comprobada

| Componente | Configuración comprobada | Contrato para la integración |
| --- | --- | --- |
| Angular | `environment.ts` y `environment.production.ts` usan `gatewayBaseUrl = http://localhost:8080`. | El navegador debe consumir únicamente el Gateway. |
| Gateway local | `server.port: 8080`; ruta `ms-auth` con `Path=/api/auth/**,/api/users/me` hacia `${MS_AUTH_BASE_URL:http://localhost:8081}`. | Base pública local: `http://localhost:8080`. |
| `ms-auth` | `server.port: 8081`; su `docker-compose.yml` expone `8081:8081`. | El Gateway usa `http://localhost:8081` como destino local por defecto. |

El Gateway local también tiene la ruta `reader` hacia `http://localhost:8081`; comparte destino/puerto con `ms-auth` y sus predicados no se solapan, pero la propiedad del proceso que atiende ese puerto debe quedar inequívoca antes de una prueba integrada. El perfil Docker del Gateway no declara una ruta `/api/auth/**` ni `/api/users/me`; por tanto, el contrato sólo está configurado para ejecución local, no para Docker.

## 2. Contratos HTTP de `ms-auth` publicados por el Gateway local

| Operación | Método y ruta pública | Solicitud comprobada | Respuesta comprobada |
| --- | --- | --- | --- |
| Login | `POST /api/auth/login` | `{ username, password }`; ambos no vacíos, `username` máximo 100 caracteres. | `200`, `AuthResponse`. Sin MFA contiene `token`, `tokenType` (`Bearer`), `expiresAt`, `expiresInSeconds`, `refreshToken`, `refreshExpiresAt`, `sessionId`, `challengeId`, `mfaRequired`. Con MFA, `mfaRequired=true` y `challengeId` identifican el desafío; no se debe tratar como sesión autenticada. |
| Verificar MFA | `POST /api/auth/mfa/verify` | `{ challengeId: UUID, code: string }`; el servicio exige exactamente seis dígitos. | `200`, `AuthResponse` con tokens y sesión cuando la verificación es válida. |
| Reenviar MFA | `POST /api/auth/mfa/resend` | `{ challengeId: UUID }`. | `202` sin cuerpo. La API no comunica al cliente si el desafío ya no existe o si agotó sus reenvíos. |
| Refresh | `POST /api/auth/refresh` | `{ refreshToken }`, no vacío y máximo 512 caracteres. | `200`, `AuthResponse` con un nuevo par access/refresh y la misma sesión. El backend consume el refresh previo, rota el par y revoca la familia si detecta reutilización. |
| Logout | `POST /api/auth/logout` | Bearer access token y `{ refreshToken }`. | `204`; revoca la sesión sólo si pertenece al sujeto autenticado. |
| Perfil seleccionado para Angular | `GET /api/users/me` | Bearer access token. | `200`, `UsuarioResponse`: `id`, `username`, `email`, `status`, `emailVerifiedAt`, `createdAt`, `updatedAt`. |

`GET /api/auth/profile` expone la misma forma de perfil, pero la decisión ya documentada para el frontend es usar `/api/users/me`. Login, MFA y refresh son públicos en `ms-auth` y Gateway; logout y perfil son protegidos.

## 3. JWT, seguridad y CORS comprobados

`ms-auth` emite access tokens **RS256** con claves RSA externas PKCS#8/X.509 en Base64 y rechaza configuración distinta a RS256, pares no coincidentes o claves menores de 2048 bits. Los claims emitidos son `iss`, `aud`, `sub` (id de usuario numérico), `iat`, `exp`, `jti` y `permissions` (lista). `issuer`, `audience`, TTL y claves provienen de variables de entorno; no se registran valores. El TTL del access token está limitado por código a 1–900 segundos.

El Gateway valida RS256 con clave pública, emisor, audiencia, `sub` positivo, `jti` y `permissions`; en las rutas protegidas opera como resource server. Su filtro elimina `X-User-Id`, `X-Authorities` y `X-Permissions` enviados por el cliente: no existe contrato de identidad por headers. `ms-auth` protege todo salvo sus rutas públicas y no configura CORS propio, coherente con que el navegador se comunique por Gateway.

El CORS Java del Gateway permite los orígenes `http://localhost:4200` y `http://10.20.10.200:4200`, métodos incluidos `GET`, `POST`, `PUT`, `DELETE`, `PATCH` y `OPTIONS`, y credenciales. El perfil Docker declara además una configuración CORS distinta y no incluye la ruta de `ms-auth`; su efecto integrado debe validarse cuando se autorice el trabajo de Gateway.

## 4. Incompatibilidades comprobadas

| Área | Angular actual | Contrato objetivo |
| --- | --- | --- |
| Rutas | `AuthService` arma `/v1/auth/tokenClasic`, `/preAuthorizationRole`, `/verify-otp-clasic`, `/refresh` y `/logout`. | `/api/auth/login`, `/mfa/verify`, `/mfa/resend`, `/refresh`, `/logout` y `/api/users/me`. |
| DTO y respuesta | Espera `jwt`, `status`, `message`, `tempToken`; OTP usa `tempToken`. | Usa `token`, `refreshToken`, fechas, `sessionId`, `challengeId`, `mfaRequired` y `permissions` en JWT. |
| Sesión | Guarda access token en `localStorage`, desafío OTP en `sessionStorage` y usa `withCredentials` para refresh por cookie. | Access y refresh sólo en memoria durante la pestaña; refresh token se envía en cuerpo; no hay cookie HttpOnly en el MVP. |
| Interceptor | Excluye rutas `/v1/auth/*`, reintenta según `jwt/status` y depende de servicios legacy. | Debe excluir `/api/auth/*`, coordinar una sola rotación con `refreshToken` en memoria y reintentar una vez. |
| Autorización cliente | Lee claim `authorities`; `authGuard` legado no está aplicado a las rutas activas. | El JWT usa `permissions`; las rutas `/app/**` deben usar un guard basado en el estado de sesión en memoria. |
| UI activa | El portal público permite entrar directamente a `/app/dashboard`; header muestra acceso pendiente. | Login y MFA deben sustituir ese acceso demostrativo; perfil y logout deben poblar el área privada tras autenticación. |

## 5. Decisiones y alcance necesario para 3.2

1. Conservar la decisión MVP: tokens únicamente en memoria; recargar exige autenticación y ningún token/desafío se persiste en Web Storage, IndexedDB, Cache API o URL.
2. Implementar el adaptador Angular contra las rutas anteriores, usando `/api/users/me` como perfil, y modelar `AuthResponse`/`UsuarioResponse` sin reutilizar los DTO legacy.
3. Definir un `SessionStore` en memoria como única fuente de token, refresh token, expiraciones, `sessionId`, perfil y permisos; el estado MFA conserva sólo `challengeId` en memoria hasta verificarse, cancelarse o caducar.
4. Sustituir o retirar del flujo activo `AuthService`, `AuthInterceptor`, `authGuard`, `LoginComponent` y `VerifyOtpComponent` legacy; no adaptar sus contratos `/v1/auth/*` ni su persistencia existente.
5. Modificar en Angular: `src/environments/environment*.ts`, `src/app/app.config.ts`, `src/app/app.routes.ts`, `src/app/core/services/auth.service.ts`, `src/app/core/interceptors/auth.interceptor.ts`, `src/app/core/guards/auth.guard.ts`, `src/app/features/auth/access-portal/access-portal.component.ts` y `src/app/layouts/private-layout/private-header.component.ts`; crear los modelos/estado y vistas de login/MFA que reemplacen las legacy. `idle.service.service.ts` y `las-routes.service.ts` requieren revisión durante el cambio por sus dependencias del servicio de autenticación y su uso de almacenamiento local.
6. Antes de validar integración real, el propietario de Gateway debe resolver la ruta Docker de `ms-auth`, confirmar el destino local `8081` y asegurar que Gateway y `ms-auth` reciben la misma clave pública, emisor y audiencia mediante secretos de entorno. No se modifica Gateway ni `ms-auth` en esta etapa.

## 6. Implementación 3.2.1 — Login y MFA Angular

Se implementó el flujo público exclusivamente a través de `gatewayBaseUrl` y `/api/auth`: `POST /login`, `POST /mfa/verify` y `POST /mfa/resend`. `AuthService` conserva en memoria el access token, refresh token, expiraciones y `sessionId` sólo tras una respuesta autenticada; `challengeId` también vive exclusivamente en memoria mientras MFA está pendiente. No se usa Web Storage, IndexedDB, cookies ni URL para token, refresh token, desafío u OTP.

Las rutas públicas `/login` y `/mfa` activan los componentes de acceso y verificación. El login distingue la respuesta `mfaRequired`; MFA exige exactamente seis dígitos, permite solicitar reenvío y redirige al login si la aplicación se recarga o no existe desafío en memoria. Los mensajes de error se derivan de códigos HTTP sin presentar el cuerpo de error del backend.

Archivos modificados: `src/environments/environment*.ts`, `src/app/app.routes.ts`, `src/app/core/services/auth.service.ts`, `src/app/core/interceptors/auth.interceptor.ts`, `src/app/features/auth/access-portal/access-portal.component.ts`, `src/app/features/auth/login/*` y `src/app/features/auth/verify-otp/*`.

Al cierre de 3.2.1 aún no estaban implementados refresh, logout remoto, perfil, guard ni autorización de rutas. El bloqueo vigente era que la ruta de autenticación sólo está comprobada en el perfil local de Gateway; Docker continúa pendiente de su propietario.

## 7. Implementación 3.2.2 — Gestión de sesión autenticada

`AuthService` implementa `POST /api/auth/refresh` con el `refreshToken` exclusivamente en memoria y actualiza atómicamente access token, refresh token rotado, expiraciones y `sessionId`. Una única instancia compartida de la renovación atiende solicitudes 401 concurrentes; cada solicitud protegida se reintenta sólo una vez con el token renovado. Si refresh falla, no hay token renovable o el reintento vuelve a 401, se limpia por completo el estado de sesión y se redirige a `/login`.

El perfil se consulta mediante `GET /api/users/me` con Bearer y se incorpora al estado en memoria (`id`, `username`, `email`, `status`, `emailVerifiedAt`, `createdAt`, `updatedAt`). Login y MFA sólo navegan al área privada después de cargar ese perfil. `POST /api/auth/logout` envía Bearer y `{ refreshToken }`; la sesión local se limpia tanto si el backend responde `204` como si la solicitud falla.

`AuthInterceptor` se registró mediante DI en `app.config.ts`. No adjunta Bearer a login, MFA ni refresh; sí lo conserva para logout y perfil. El encabezado privado muestra `username` del perfil y expone el cierre de sesión. Archivos modificados: `src/app/core/services/auth.service.ts`, `src/app/core/interceptors/auth.interceptor.ts`, `src/app/app.config.ts` y `src/app/layouts/private-layout/private-header.component.ts`.

No se implementaron guards ni autorización por permisos. Los tokens y el perfil de sesión no se persisten en Web Storage, IndexedDB, cookies ni URL. Sigue pendiente validar la integración real y resolver la ruta de `ms-auth` en el perfil Docker del Gateway; no se modificó ninguno de esos componentes.
