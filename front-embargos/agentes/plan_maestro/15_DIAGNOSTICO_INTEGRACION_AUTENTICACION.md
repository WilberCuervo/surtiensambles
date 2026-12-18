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

## 8. Implementación 3.2.2-R — Estabilización de sesiones autenticadas

Fecha de validación: 18 de diciembre de 2026. Línea base protegida en la rama local backup/surtiensambles-baseline-2026-12-17 (03382a5). Desarrollo en feature/frontend-session-stabilization.

### Decisiones implementadas

- AuthInterceptor compara URLs mediante URL, resuelve las relativas con la base real del documento y limita Bearer al origen y subruta API del Gateway configurado. Los endpoints públicos se comparan por método y ruta exacta. Una respuesta de un destino externo jamás inicia refresh.
- AuthService conserva los tokens en memoria. La generación de sesión delimita las operaciones de login, MFA, perfil, refresh y logout. Una respuesta anterior se descarta y su error no finaliza una sesión posterior.
- El estado observable distingue anonymous, mfa-pending, authenticated, refreshing, unavailable y expired. Las fechas de expiración proceden de ms-auth. Antes de enviar una operación protegida con access token vencido se coordina la renovación, si es posible.
- El refresh comparte una sola solicitud por generación mediante RxJS. Se valida que la respuesta conserve el identificador de sesión y rote el refresh token. Un 401 tardío que utilizó un access token anterior puede reintentarse una vez con el token vigente.
- Logout captura las credenciales de su sesión y revoca mediante el contrato existente. Si el access token expiró, se intenta renovar previamente; si esa renovación es rechazada o indeterminada se elimina el estado local. La solicitud de logout utiliza las credenciales capturadas y queda fuera de la renovación automática para evitar mezclar tokens. El cierre y las redirecciones tardías quedan asociados a su generación.
- Se corrigieron las referencias de IdleService y sus pruebas, así como las importaciones obsoletas de las pruebas del interceptor y del servicio de última ruta.

### Política de errores

| Situación | Tratamiento |
| --- | --- |
| 401 en operación protegida | Renovar o reutilizar el token vigente si ya se rotó; un único reintento. |
| Segundo 401 | Finalizar únicamente la sesión correspondiente. |
| 403, 500 o error de conectividad de una operación protegida | Propagar el error conservando la sesión vigente. |
| Refresh 401 / INVALID_REFRESH_TOKEN | Descartar la sesión y solicitar login. |
| Refresh con timeout de 20 segundos, desconexión, error ambiguo o respuesta inválida | Estado unavailable, eliminación del par de tokens y reautenticación. |

Un refresh de resultado indeterminado puede haber sido consumido por ms-auth antes de perder la respuesta. Por ello su reutilización queda bloqueada; no se añade idempotencia ni cambios de contrato backend. El logout elimina inmediatamente sus credenciales locales al enviar la revocación; si el servidor no confirma la revocación, esta queda sin verificar.

### Evidencia de validación

| Comando / comprobación | Resultado |
| --- | --- |
| npm run build -- --progress=false | Exit 0; bundle inicial 879,61 kB, advertencia de presupuesto de 500 kB. |
| tsc --noEmit -p tsconfig.app.json | Exit 0. |
| tsc --noEmit -p tsconfig.auth.spec.json | Exit 0. |
| ng run angular-login:test-auth --watch=false --browsers=ChromeHeadless --progress=false | Exit 0; 25 casos superados, 0 fallos, 0 omitidos. |
| tsc --noEmit -p tsconfig.spec.json | Exit 2; siete errores heredados (antes once). |
| npm test -- --watch=false --browsers=ChromeHeadless --progress=false | Exit 1; bloqueada antes de ejecutar casos por los siete errores heredados. |

La suite test-auth usa Jasmine/Karma y HttpTestingController con el interceptor real. Cubre origen y ruta, URL relativa, endpoints públicos, login y MFA, renovación concurrente y tardía, timeout y resultado ambiguo, expiración, reintentos 403/500/401, logout y respuestas de generaciones anteriores. ChromeHeadless estándar se conectó a Karma mediante ejecución autorizada fuera del sandbox, sin desactivar las protecciones del navegador. No se han eliminado las pruebas generales.

### Limitaciones y continuidad

La suite general conserva dos importaciones heredadas incorrectas y cinco referencias al antiguo environment.apiPrefix. Quedan pendientes la validación end-to-end con Gateway/ms-auth/PostgreSQL, las pruebas PostgreSQL omitidas de la línea base y los fallos históricos de correo/SMTP. La fase estabiliza el frontend y queda validada por su suite específica; la certificación integral del sistema permanece pendiente. Fase 3.2.3 (guards y permisos), offline-first y Gateway G3 requieren sus respectivas autorizaciones.

## 9. Fase 3.2.3 — Guards y autorización basada en permisos

Línea base aprobada: 325d8d0. Rama de trabajo feature/frontend-rbac-authorization. Fecha de validación: 18 de diciembre de 2026.

### A. Política de autenticación y navegación

- AuthGuard funcional se aplica mediante canActivate y canActivateChild a /app. Sus resultados son una autorización o un UrlTree hacia login/MFA. Las rutas públicas /, /login y /mfa conservan su acceso; MFA exige el desafío activo.
- resolveNavigationSession comparte el ciclo de AuthService. Durante refreshing espera el resultado de la renovación existente; si el acceso expiró y queda una sesión renovable, invoca refreshSession, sin implementar otra rotación. Se comprueba la generación de sesión después de renovar. Una sesión anónima, no validable o con renovación rechazada no autoriza la navegación.
- returnUrl se restringe al árbol primario interno /app, con segmentos válidos, sin destinos externos, rutas auxiliares ni traversal. Se conserva entre login y MFA y se utiliza al completar la autenticación. Una entrada inválida conduce al dashboard.
- En el layout activo, los cambios de sesión y NavigationEnd reevalúan todos los segmentos privados. El contenido se oculta al quedar sin autorización; una pérdida de permisos redirige a acceso denegado y la pérdida de sesión redirige al login. Las suscripciones terminan al destruir el layout.

### B. Autorización por permisos

AuthorizationService evalúa exclusivamente el claim permissions del JWT vigente, con comparación exacta. Los códigos canónicos del backend tienen máximo 100 caracteres, letras mayúsculas, dígitos y guiones bajos simples. Un claim ausente, no-array o con cualquier elemento inválido equivale a una colección vacía. Los permisos se obtienen en memoria y se recalculan al cambiar el estado de AuthService; no se almacenan ni se aceptan como datos externos. El backend continúa siendo la frontera de seguridad definitiva.

Los permisos administrativos comprobados en RbacAuthorities son ROLE_READ, ROLE_MANAGE, PERMISSION_READ, PERMISSION_MANAGE, USER_READ y USER_ROLE_MANAGE. Esta fase no crea pantallas administrativas ni asigna permisos comerciales nuevos.

Cada ruta privada alcanzable debe declarar data.access explícitamente, incluidos los segmentos intermedios y lazy-loaded. PermissionGuard exige una sesión válida y evalúa la política de cada ancestro de ruta:

| Configuración | Resultado |
| --- | --- |
| { kind: 'authenticated' } | Cualquier sesión autenticada válida, sin permisos adicionales. |
| { kind: 'permissions', permissions: ['ROLE_READ'] } | Exige ROLE_READ; ALL por defecto. |
| { kind: 'permissions', permissions: ['ROLE_READ', 'USER_READ'], policy: 'ALL' } | Exige ambos. |
| { kind: 'permissions', permissions: ['ROLE_READ', 'USER_READ'], policy: 'ANY' } | Exige al menos uno. |
| Lista vacía, acceso ausente o política inválida | Denegación. |

Actualmente /app, /app/dashboard y /app/access-denied declaran authenticated. La pantalla de acceso denegado conserva la sesión y ofrece regresar al dashboard. Las rutas restringidas con códigos reales del backend utilizadas para verificar ALL y ANY existen únicamente en el código de pruebas.

Para incorporar un futuro módulo, declarar su política aprobada en data.access de la ruta dentro de /app, incluyendo los segmentos hijos, y apuntar el menú a su entrada estática. Por ejemplo, una futura consulta de roles podría requerir ROLE_READ, previa autorización funcional. El sidebar consulta las políticas de las rutas del Router mediante AuthorizationService, comparte la evaluación de los guards y oculta enlaces desconocidos o restringidos. Los módulos futuros sin ruta permanecen como opciones informativas para usuarios autenticados. Las entradas de menú de módulos lazy deben tener una ruta estática de entrada con política explícita.

El refresh, logout y nuevo login actualizan el conjunto de permisos. La pérdida de un permiso que exige la ruta activa oculta el contenido y redirige a acceso denegado, sin cerrar una sesión válida.

### C. Evidencia de validación

| Validación | Resultado |
| --- | --- |
| TypeScript aplicación, autenticación, RBAC y shell | Exit 0 |
| Build Angular | Exit 0; bundle inicial 882,87 kB, advertencia de presupuesto 500 kB. |
| test-auth | 25 casos superados de 25. |
| test-rbac | 22 casos superados de 22. |
| test-shell | 7 casos superados de 7. |
| TypeScript suite general | Exit 2; los siete errores heredados de la línea base. |
| Suite general | Exit 1; bloqueada antes de ejecutar casos por los mismos errores. |

Las suites se ejecutan con ChromeHeadless estándar, fuera del sandbox mediante autorización, con las protecciones del navegador habilitadas. Para test-shell se sustituye el lanzador antiguo por la configuración estándar de Angular CLI. Se mantienen las pruebas anteriores de autenticación y se actualizan las pruebas existentes del shell a la política de navegación privada aprobada. La nueva suite test-rbac valida navegación real, MFA, retorno interno, renovación, ALL/ANY, revocación durante navegación activa y cambios del menú.

La suite general conserva dos importaciones heredadas incorrectas y cinco referencias al antiguo environment.apiPrefix, registradas como deuda técnica fuera de esta fase. Continúan pendientes la integración end-to-end con servicios reales, Gateway G3 y las validaciones de infraestructura de la línea base. No se modificaron los contratos de ms-auth ni Gateway.
