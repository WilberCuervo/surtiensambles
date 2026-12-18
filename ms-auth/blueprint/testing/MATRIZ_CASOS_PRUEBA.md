# Matriz de casos de prueba de `ms-auth`

Fuente de rutas: controllers actuales y `SecurityConfig`. Códigos HTTP son los declarados o mapeados por controller/handlers; casos que dependen de DB/proveedor requieren confirmación manual. No hay OpenAPI en el microservicio.

## Capas e instrumentos

| Tramo | Componentes reales | Tipo reactivo / persistencia |
|---|---|---|
| Web | `AuthController`, `UsuarioController`, `PasswordController`, `RolesController`, `PermissionsController`, `UserAuthorizationController`; DTO con Jakarta Validation | WebFlux `Mono`/`Flux`; validación en borde |
| Aplicación | `RegisterUserService`, `LoginUseCase`, `SessionService`, `RbacService`, `MfaService`, `AccountProtectionService`, `CambiarPasswordUseCase`, `RecuperarPasswordUseCase`, `VerifyEmailUseCase`, servicios identity | Composición Reactor; transacciones mediante `TransactionRunner` donde implementado |
| Puertos | `application.port.in/out` (usuario, credential, RBAC, sesión, token, correo, notificación, password hasher, auditoría, transacción) | Interfaces reactivas `Mono`/`Flux` |
| Adaptadores | `infrastructure.drivenadapters.postgres.adapter/*RepositoryAdapter`, repositorios Spring Data R2DBC y `DatabaseClient`; `JwtService`; BCrypt; SMTP; crypto; auditoría SLF4J | PostgreSQL R2DBC en peticiones; JDBC Flyway en arranque; BCrypt/SMTP usan `boundedElastic` |
| Evidencia automatizada existente | `MsAuthApplicationTests` usa `WebTestClient`; tests de aplicación, JWT y adaptadores usan `StepVerifier`; `PostgresV5IntegrationTest` | Tests de API con puertos mock; integración SQL opt-in en schema aleatorio; no es concurrencia del servicio R2DBC |

El test de funcionalidad demuestra resultado HTTP/estado del flujo. Reactividad requiere comprobar señales y ejecución no bloqueante/cancelación/concurrencia; no se infiere por devolver `Mono`/`Flux`.

## Endpoints observados

`Bearer` significa JWT válido. Las rutas POST listadas en `SecurityConfig` son públicas en el filtro. El resto exige Bearer; rutas RBAC además usan `@PreAuthorize`.

| ID | Método y ruta | Controller → caso de uso | PostgreSQL/reactividad | Acceso | Datos previos y resultado esperado | Negativas / estado |
|---|---|---|---|---|---|---|
| P0 | GET `/actuator/health` | Actuator | Health indicators; endpoint Actuator | JWT requerido por `.anyExchange().authenticated()` | sin token 401; con token y DB sana → 200 `UP` | HTTP real pendiente; no es health probe público |
| P1 | POST `/api/auth/register` | Auth → `RegisterUserService` | existe username/email → INSERT usuario+credential transaccional; BCrypt offload | público | body `username,email,password` → 201 `UsuarioResponse`; estado inicial pendiente de verificación | body inválido 400; duplicado 409; implementado base |
| P2 | POST `/api/auth/login` | Auth → `LoginUseCase`, `AccountProtectionService`, `SessionService` | lectura usuario/credential/RBAC; guarda sesión+refresh; BCrypt `boundedElastic` | público | usuario ACTIVE/verificado, credential ACTIVE → 200 `AuthResponse` o challenge si MFA activo | credencial mala/usuario no activo → 401 uniforme; lockout configurable; implementado con prerequisito |
| P3 | POST `/api/auth/refresh` | Auth → `SessionService.refresh` | transacción; `SELECT ... FOR UPDATE`; consume hash y guarda replacement | público | refresh vigente → 200 token/refresh nuevos | replay/expirado → 401; replay consume política revoke-family; carrera DB pendiente |
| P4 | POST `/api/auth/logout` | Auth → `SessionService.logout` | bloquea refresh; revoca token y sesión propietaria | Bearer | refresh propio → 204 | token de otra sesión no revoca; JWT access permanece válido hasta expirar; implementado base |
| P5 | POST `/api/auth/logout-all` | Auth → `SessionService.revokeAll` | revoca refresh y sesiones del subject | Bearer | usuario activo → 204 | sin token 401; implementado base |
| P6 | GET `/api/auth/sessions` | Auth → `SessionService.listSessions` | SELECT sesiones de usuario | Bearer | respuesta lista de `SessionView` | sin token 401; implementación presente |
| P7 | DELETE `/api/auth/sessions/{sessionId}` | Auth → `SessionService.revokeSession` | revoca refresh y sesión si es propietaria | Bearer | UUID propio → 204 | UUID ajeno/inexistente produce vacío/204 por servicio actual; autorización por propiedad pendiente de caso explícito; implementar no probado |
| P8 | GET `/api/auth/profile` | Auth → `GetUserUseCase` | SELECT por subject JWT | Bearer | usuario actual → 200 `UsuarioResponse` | sin/invalid JWT 401; no se acepta ID de cliente; implementado base |
| P9 | GET `/api/users/me` | Usuario → `GetUserUseCase` | SELECT por subject | Bearer | 200 perfil | header/path no cambia identidad; WebTestClient cubre; implementado |
| P10 | PUT `/api/users/me` | Usuario → `UpdateUserUseCase` | comprueba unicidad y persiste | Bearer | username/email válidos → 200 | inválido 400, duplicado 409; cambio email limpia verificación; cubierto unitario, API manual pendiente |
| P11 | DELETE `/api/users/me` | Usuario → `DeleteUserUseCase` | baja lógica estado DELETED | Bearer | mutación irreversible a efectos del test; no incluida en colección | omitida por política no destructiva; API existe |
| P12 | POST `/api/auth/password/change` | Password → `CambiarPasswordUseCase` | comprueba hash, persiste hash y revoca sesiones | Bearer | password actual y nueva válida (>=12 chars con reglas) → 204 | actual incorrecta 401; política inválida 400; implementado; API manual pendiente |
| P13 | POST `/api/auth/password/recovery` | Password → `RecuperarPasswordUseCase` | usuario/credential; guarda digest 30 min; intenta notificar, error absorbido | público | email → 200 mensaje neutral | desconocido no enumera; adapter no disponible; token no recuperable por API; parcial/bloqueado para completar |
| P14 | POST `/api/auth/password/reset` | Password → `RecuperarPasswordUseCase.completeRecovery` | consume token hash, actualiza credential, revoca refresh/sesiones | público | token válido de 1 uso → 204 | token inválido/expirado/repetido → error 400 según `IllegalArgumentException`; falta canal para obtener token; parcial |
| P15 | POST `/api/auth/email/verification` | Auth → `VerifyEmailUseCase.request` | guarda digest; llama NotificationPort; audita delivery fail/success | público | email pendiente → 202 | el adaptador mail deshabilitado genera error que usecase captura; token no retorna; endpoint parcial |
| P16 | POST `/api/auth/email/verification/confirm` | Auth → `VerifyEmailUseCase.confirm` | consume digest en transacción y activa usuario | público | token válido → 200 `{verified:true}` | token inválido/consumido/expirado → 200 `{verified:false}`; sin token entregado, flujo bloqueado |
| P17 | POST `/api/auth/mfa/verify` | Auth → `MfaService.verify` | consume challenge hash con contador; si válido emite sesión | público | UUID challenge + OTP de correo → 200 `AuthResponse` | challenge/código incorrecto → 401; requiere `MFA_ENABLED`, pepper y SMTP; parcial |
| P18 | POST `/api/auth/mfa/resend` | Auth → `MfaService.resend` | reserva resend atómico/contadores y notifica | público | challenge activo → 202 | límites/resend; challenge inexistente se completa neutralmente; requiere config; parcial |
| P19 | POST `/api/roles` | Roles → `RbacService.createRole` | busca/INSERT rol | `ROLE_MANAGE` | `{code,nombre,descripcion}` → 201 + id | duplicado 409, formato/entrada 400, sin permiso 403; implementado base, sin seed |
| P20 | GET `/api/roles` | Roles → `listRoles` | R2DBC `Flux` | `ROLE_READ` | 200 lista | no token 401/sin permiso 403; implementado |
| P21 | GET `/api/roles/{id}` y GET `/api/roles/code/{code}` | Roles → `getRole/getRoleByCode` | SELECT | `ROLE_READ` | 200 RoleResponse | inexistente 404; implementado |
| P22 | PUT `/api/roles/{id}` | Roles → `updateRole` | UPDATE lógico | `ROLE_MANAGE` | nombre/descr/activo → 200 | id inexistente 404, inválido 400; código estable; implementado |
| P23 | DELETE `/api/roles/{id}` | Roles → `deactivateRole` | UPDATE `activo=false` | `ROLE_MANAGE` | 200 RoleResponse desactivado | no borra fila; implementado |
| P24 | PUT/DELETE `/api/roles/{roleId}/permissions/{permissionId}` | Roles → associate/revoke permission | vínculo rol-permiso transaccional | `PERMISSION_MANAGE` | 204 | duplicado 409, ausente 404, rol/permiso inactivo 400; implementado base |
| P25 | GET `/api/roles/{roleId}/permissions` | Roles → `permissionsForRole` | joins R2DBC `Flux` | `PERMISSION_READ` | 200 lista | rol inexistente 404; implementado |
| P26 | POST `/api/permissions` | Permissions → `createPermission` | busca/INSERT permiso | `PERMISSION_MANAGE` | body code/nombre/descr → 201 | duplicate 409, invalid 400; implementado |
| P27 | GET `/api/permissions`, GET `/{id}`, GET `/code/{code}` | Permissions → list/get | R2DBC `Flux`/`Mono` | `PERMISSION_READ` | 200 | inexistente 404; implementado |
| P28 | PUT `/api/permissions/{id}` | Permissions → `updatePermission` | UPDATE | `PERMISSION_MANAGE` | nombre/descr/activo → 200 | inexistente 404, inválido 400; implementado |
| P29 | DELETE `/api/permissions/{id}` | Permissions → `deactivatePermission` | UPDATE `activo=false` | `PERMISSION_MANAGE` | 200 | desactivación lógica; implementado |
| P30 | PUT/DELETE `/api/users/{userId}/roles/{roleId}` | UserAuthorization → assign/revoke | comprueba user/role/relación; escribe N:M | `USER_ROLE_MANAGE` | sin body → 204 | user/role no existente 404, relación repetida/ausente 409/404; implementado |
| P31 | GET `/api/users/{userId}/roles` y GET `/permissions` | UserAuthorization → roles/effectivePermissions | joins R2DBC `Flux` | `USER_READ` | 200 listas | usuario inexistente 404; usuario DELETED da lista vacía; implementado |

## Negativas críticas y cobertura

| Caso | Prueba actual / objetivo | Resultado esperado | Estado |
|---|---|---|---|
| Sin Bearer en ruta protegida | `MsAuthApplicationTests` + Postman | 401, `UNAUTHORIZED` | automatizado API con mocks y manual |
| JWT firmado inválido/malformado/expirado | `JwtServiceTest`; colección para malformado, espera de TTL para expirado | 401, no detalle sensible | JWT unitario; expiración HTTP manual pendiente |
| Inyectar `X-Permissions` / `X-User-Id` | `MsAuthApplicationTests` | no eleva permisos ni cambia subject | automatizado con mocks |
| RBAC sin permiso | `MsAuthApplicationTests` | 403 | automatizado con mocks |
| Password error y usuario inexistente | `LoginUseCaseTest` | mismo 401 | unitario; HTTP completo parcial |
| Lockout de cuenta | `AccountProtectionServiceTest`, migración V6 y Postman requests 06.6–06.7 | intentos hasta umbral; login correcto bloqueado durante lock duration | implementado; falta ejecutar contra DB local |
| Refresh anterior reaparece | `SessionServiceTest` | 401 y revocación de family | unitario con mocks; PostgreSQL concurrente pendiente |
| Consumo concurrente de refresh | `PostgresRefreshRotationConcurrencyTest` corre SQL de bloqueo/consumo/revocación contra schema aislado; no invoca SessionService R2DBC | una rotación y un replay; no quedan filas ACTIVE y sesión/familia quedan revocadas | añadido, opt-in; no ejecutado por faltar PostgreSQL/opt-in |
| Cancelación/backpressure/timeouts event-loop | No se encontró prueba integral | sin fugas ni bloqueo; demanda específica | pendiente |
| Enumeración recovery/email | use-case tests, verificar diferencias de status/logs | cuerpo/status neutro; no token | funcional parcial por canal ausente |
| SQL persistencia/migraciones | `PostgresV5IntegrationTest`, opt-in; solo V5 | constraints/consumo atómico | bloqueado hasta DB aislada; no valida V6 ni flujos R2DBC |
| Baja de usuario | controller/usecase | estado DELETED | no ejecutar por no destructivo; endpoint presente |
