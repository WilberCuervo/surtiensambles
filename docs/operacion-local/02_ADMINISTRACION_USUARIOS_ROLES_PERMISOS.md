# 02 — Administración de usuarios, roles y permisos

Use el [entorno manual aislado](01_DESPLIEGUE_LOCAL_MANUAL.md), la [colección Postman](postman/surtiensambles-local.postman_collection.json) y su [entorno](postman/surtiensambles-local.postman_environment.json). El servicio responsable es `ms-auth`; los contratos se verificaron contra sus controladores, DTO, `SecurityConfig`, `RbacAuthorities`, casos de uso y las migraciones V1–V6. Gateway conserva los paths y aplica RS256; el host de todas las rutas de negocio aquí listadas es `http://localhost:8080`.

## 1. Identidades y política real

| Estado | Comportamiento |
| --- | --- |
| `PENDING_VERIFICATION` | Estado inicial de registro, login no habilitado hasta verificar correo. |
| `ACTIVE` | Identidad activa; login exige credencial activa, correo verificado y protección de cuenta sin bloqueo. |
| `DISABLED` | Estado admitido por el modelo, login denegado; no existe API administrativa para cambiarlo. |
| `DELETED` | Eliminación lógica de la propia identidad; login denegado. No se ofrece restauración por API. |

`UsuarioRequest` exige username (máximo 100 caracteres, normalizado a minúsculas), email válido (máximo 254) y password no vacío. `RegisterUserService` usa BCrypt y no aplica explícitamente el mínimo de 12 caracteres del cambio/reset de contraseña; para toda cuenta local use al menos 12 caracteres y como máximo 72 bytes UTF-8 compatibles con BCrypt. La propuesta de contraseña dummy del propietario cumple esa longitud (18 caracteres ASCII, sin requisito adicional de composición en el código). Introdúzcala manualmente en Postman o mediante una variable local; su valor literal no forma parte de este manual ni de un archivo versionado. La política de cambio y recuperación exige que el valor nuevo sea distinto para cambio propio y cumple ese límite de hasta 72 bytes (mínimo 12 caracteres).

El registro no envía de por sí un correo ni otorga roles. Solicite la verificación con el endpoint correspondiente. La confirmación activa al usuario pendiente; cambiar el email mediante perfil borra `emailVerifiedAt` y requiere volver a verificar. Consulte [protección de cuenta](../../ms-auth/docs/account-protection.md); los parámetros predeterminados son cinco fallos y 900 s de bloqueo. Los errores se mantienen neutrales para evitar enumeración de cuentas; no repita intentos sin control.

## 2. Crear la cuenta `wcuervo` y el primer administrador

El mecanismo real es **bootstrap DBA controlado de una identidad verificada**, según [RBAC](../../ms-auth/docs/RBAC.md). No hay endpoint público de administración inicial ni migración que genere administradores. El procedimiento siguiente se limita a la base manual `surtiensambles_local`, con el usuario de DB `surti_local`. Para un entorno remoto, la provisión exige aprobación y auditoría operativa por dos responsables.

### 2.1. Registro y verificación local

1. Inicie el laboratorio con `MAIL_HOST=mailpit`, `MAIL_ENABLED=true`, sin relay ni proveedor SMTP externo. Verifique que `http://localhost:18026` corresponde a Mailpit de `surti-local-mailpit`. Si usa IntelliJ, el destino es `localhost:11025`.
2. Importe la colección y el entorno de este manual. Establezca en los **valores locales** de Postman `username=wcuervo`, `email=wjcl8901@gmail.com` y `password` con la contraseña dummy propuesta en la solicitud del propietario (o una nueva contraseña de desarrollo). El correo indicado se usa exclusivamente como destinatario capturado por Mailpit, sin entregar mensajes a Gmail.
3. En `02 — Registro de usuarios`, envíe **Registrar usuario**. Debe obtener HTTP 201, `id` y `status=PENDING_VERIFICATION`. Se captura `userId`. Si obtiene 409, revise que esté usando la base aislada y no intente duplicar la identidad.
4. Envíe **Solicitar verificación por Mailpit**. HTTP 202 es una respuesta neutral. Abra Mailpit, busque el destinatario correcto y el asunto `Verify your email address`. Con `EMAIL_VERIFICATION_BASE_URL` vacío el cuerpo contiene el token para confirmar la cuenta. Copie ese token a `verificationToken` en los valores locales de Postman y ejecute **Confirmar token de verificación**. HTTP 200 con `verified:true` acredita la activación. Un `verified:false` requiere solicitar otro token válido.
5. Ejecute **Login principal**. Con MFA apagado obtendrá `token`, `refreshToken` y `sessionId`. El perfil debe mostrar `status=ACTIVE` y una marca de verificación. `GET /api/roles` dará 403 antes del bootstrap.

### 2.2. Provisionar privilegios (una sola vez)

Revise `bootstrap-admin.sql` y confirme que corresponde al entorno exclusivamente local. El SQL valida `current_database()` y `current_user`, bloquea las tablas RBAC durante la transacción, comprueba la identidad activa, verificada y su credencial activa, y exige un RBAC vacío. Crea el rol `LOCAL_ADMIN` y enlaza exactamente los seis permisos definidos en `RbacAuthorities`; no escribe credenciales ni cambia el estado de la cuenta. Si ya existe RBAC, aborta y deja los datos intactos. No se debe modificar este control para ejecutar el procedimiento contra una base existente del propietario.

Desde Bash WSL, en `docs/operacion-local`:

```bash
docker exec surti-local-postgres psql -X -U surti_local -d surtiensambles_local \
  -c 'SELECT current_database(), current_user;'
# Revisar datos sin hashes ni tokens. Seleccionar exactamente la identidad aprobada.
docker exec surti-local-postgres psql -X -U surti_local -d surtiensambles_local \
  -c "SELECT id,username,email,status,email_verified_at FROM usuario WHERE username='wcuervo';"
docker exec -i surti-local-postgres psql -X -v ON_ERROR_STOP=1 \
  -U surti_local -d surtiensambles_local \
  -v bootstrap_user=wcuervo -v bootstrap_email=wjcl8901@gmail.com < bootstrap-admin.sql
```

El resultado esperado es una fila con `user_id`, `role_code=LOCAL_ADMIN` y `permissions=6`, seguida de `COMMIT`. Conserve evidencia de la identidad aprobada, quién ejecutó el procedimiento y fecha, sin adjuntar tokens ni contraseñas. Repita lectura SQL para revisar:

```sql
SELECT u.username, r.code AS rol, p.code AS permiso
FROM usuario u JOIN usuario_rol ur ON ur.usuario_id = u.id
JOIN rol r ON r.id = ur.rol_id JOIN rol_permiso rp ON rp.rol_id = r.id
JOIN permiso p ON p.id = rp.permiso_id
WHERE u.username = 'wcuervo' AND r.activo AND p.activo ORDER BY p.code;
```

El JWT emitido antes del bootstrap no contiene los permisos nuevos. Realice un login nuevo o renueve una sola vez y sustituya el par de tokens. `GET /api/roles` y `GET /api/permissions` deben devolver 200. Guarde `profileUserId` de **Perfil propio**, que distingue el administrador del `userId` objetivo de asignaciones.

## 3. Usuarios sintéticos adicionales

Cada cuenta sigue registro, solicitud de verificación, confirmación por Mailpit y login con contraseña local distinta. No hay permisos comerciales en esta plataforma base. Proponga roles de prueba basados únicamente en autoridades implementadas:

| Username | Correo | Rol / permisos a asignar |
| --- | --- | --- |
| `demo.operador` | `demo.operador@example.test` | `LOCAL_OPERADOR`: ROLE_READ, PERMISSION_READ, USER_READ (consulta administrativa limitada) |
| `demo.consulta` | `demo.consulta@example.test` | `LOCAL_CONSULTA`: ROLE_READ |
| `demo.sinpermisos` | `demo.sinpermisos@example.test` | Sin asignaciones; acceso a perfil propio y dashboard |
| `demo.mfa` | `demo.mfa@example.test` | Sin asignaciones; para prueba de MFA global |

Procedimiento Postman, siempre con el Bearer del administrador para acciones RBAC:

1. Para crear una cuenta, cambie temporalmente `username`, `email`, `password` a sus datos sintéticos y ejecute las tres solicitudes de registro/verificación. Estas son públicas y no sustituyen los tokens administrativos. `userId` conserva la identidad objetivo recién registrada. Vuelva a configurar `username/password` del administrador antes de un nuevo login; no mezcle tokens de dos cuentas. Use `testUsername/testPassword` y **Login descartable** para una segunda sesión independiente.
2. Establezca `roleCode=LOCAL_OPERADOR`, `roleName=Operador local`, descripción y envíe **Crear rol de prueba**, 201. `roleId` se captura. Para un rol ya existente, consulte por código.
3. Para cada permiso requerido, configure `permissionCode` (`ROLE_READ`, `PERMISSION_READ`, `USER_READ`) y ejecute **Consultar permiso por código**; `permissionId` se captura. **Asociar permiso a rol** mediante PUT devuelve 204. Los permisos existen desde bootstrap, así que la creación repetida devolvería 409; no cree códigos comerciales.
4. Con el `userId` de `demo.operador` y el `roleId` correcto, establezca `confirmAction=AUTORIZO_LOCAL_DESCARTABLE` y ejecute **Asignar rol a usuario objetivo**. La confirmación se consume en el envío. Consulte sus roles y permisos efectivos. Repita con `LOCAL_CONSULTA` y `demo.consulta`. No asigne rol a los otros dos usuarios.
5. Con un JWT separado, `demo.consulta` puede GET `/api/roles` pero recibe 403 en `/api/permissions` o las operaciones `ROLE_MANAGE`; `demo.operador` puede consultar roles/permisos y asignaciones de otros usuarios, pero no asignar roles ni administrar permisos. `demo.sinpermisos` puede consultar su perfil y acceder al dashboard, pero recibe 403 en catálogos RBAC.
6. Para retirar acceso, revoque la relación Usuario-Rol o Rol-Permiso y verifique el nuevo JWT mediante refresh/logout/login. No retire el único rol del administrador inicial. `demo.mfa` se prueba cambiando `MFA_ENABLED=true` únicamente en el proceso local y recreando `ms-auth` según el manual 01. En el contrato actual este interruptor exige MFA a **todos** los usuarios que inicien sesión mientras esté activo; no hay habilitación por usuario.

## 4. Autenticación, autorización y datos

```mermaid
erDiagram
    USUARIO ||--|| CREDENTIAL : posee
    USUARIO ||--o{ USUARIO_ROL : tiene
    ROL ||--o{ USUARIO_ROL : asignado
    ROL ||--o{ ROL_PERMISO : contiene
    PERMISO ||--o{ ROL_PERMISO : asignado
    USUARIO ||--o{ AUTH_SESSION : inicia
    AUTH_SESSION ||--o{ AUTH_REFRESH_TOKEN : rota
```

```mermaid
flowchart LR
    A[Usuario y credencial BCrypt] --> B[ms-auth autentica]
    B --> C[Roles y permisos activos]
    C --> D[JWT RS256 con permissions]
    D --> E[Gateway valida firma y claims]
    E --> F[ms-auth autoriza endpoint]
    D --> G[Angular evalúa guards y menú]
```

La autenticación acredita la identidad por credencial y, cuando se exige, MFA. La autorización decide acciones por permisos efectivos: unión sin duplicados de permisos **activos** de roles **activos** asignados a la identidad. Gateway verifica firma, issuer, audience, fechas, subject y claim `permissions`; sanea headers de identidad aportados por clientes. Las reglas `@PreAuthorize` de cada controlador en `ms-auth` son la autorización definitiva. Angular analiza permisos en memoria para guard/menu, sin constituir una frontera de seguridad. En el MVP no hay pantallas administrativas; use Postman. Los permisos de un JWT ya firmado no cambian hasta nuevo login o refresh. Logout, revocación y reuse rechazan refresh, mientras el JWT anterior conserva acceso hasta `exp`. TTL manual propuesto 300 s; límite configurado 1–900 s. Véase [política G4](../../front-embargos/docs/SECURITY_E2E_G4.md).

## 5. Contratos HTTP

Todos los ejemplos tienen base `http://localhost:8080`. `P` indica público, `JWT` autenticado sin permiso adicional, otro código indica Bearer más ese permiso exacto. En todos `Accept: application/json`; con body usar `Content-Type: application/json`; en JWT enviar `Authorization: Bearer <accessToken>`. No incluya password ni token en parámetros URL o logs. Los ejemplos usan marcadores seguros y valores de prueba; los campos de fecha son ISO-8601 y los id de usuario/rol/permiso son enteros positivos de tipo Long; id de sesión/desafío son UUID.

### Modelos de respuesta

```json
{"id":42,"username":"demo.consulta","email":"demo.consulta@example.test","status":"ACTIVE","emailVerifiedAt":"2026-01-01T12:00:00Z","createdAt":"2026-01-01T11:59:00Z","updatedAt":"2026-01-01T12:00:00Z"}
```

`UsuarioResponse` en registro devuelve `PENDING_VERIFICATION` y `emailVerifiedAt:null`. Respuesta `AuthResponse` de login, verify o refresh:

```json
{"token":"<jwt>","tokenType":"Bearer","expiresAt":"2026-01-01T12:05:00Z","expiresInSeconds":300,"refreshToken":"<opaco>","refreshExpiresAt":"2026-01-08T12:00:00Z","sessionId":"00000000-0000-4000-8000-000000000001","challengeId":null,"mfaRequired":false}
```

MFA requerido devuelve `mfaRequired:true`, `challengeId:<UUID>`, `token:null`, `refreshToken:null`, `sessionId:null`, `expiresAt:null`, `refreshExpiresAt:null`, `expiresInSeconds:0`, `tokenType:"Bearer"` según el controlador. Rol y permiso comparten forma:

```json
{"id":10,"code":"LOCAL_CONSULTA","nombre":"Consulta local","descripcion":"Lectura de roles","activo":true,"createdAt":"2026-01-01T12:00:00Z","updatedAt":"2026-01-01T12:00:00Z"}
```

Para permiso, un ejemplo real de `code` es `ROLE_READ`. Las listas devuelven arreglos de estos objetos. Sesiones (`SessionView`):

```json
[{"id":"00000000-0000-4000-8000-000000000001","createdAt":"2026-01-01T12:00:00Z","expiresAt":"2026-01-31T12:00:00Z","lastActivityAt":"2026-01-01T12:00:00Z","revokedAt":null,"revocationReason":null,"active":true}]
```

Use `{}` únicamente en la prueba negativa de DTO. `—` en una fila significa sin body. El estado exitoso 202 o 204 sin respuesta se verifica por código HTTP (202 neutral para notificación, 204 vacío).

### Identidad, autenticación, correo y MFA

| Método y ruta | Acceso | Ejemplo body | Resultado | Errores frecuentes |
| --- | --- | --- | --- | --- |
| POST `/api/auth/register` | P | `{"username":"demo.consulta","email":"demo.consulta@example.test","password":"<entrada local>"}` | 201 UsuarioResponse | 400 inválido; 409 duplicado |
| POST `/api/auth/email/verification` | P | `{"email":"demo.consulta@example.test"}` | 202 vacío neutral | 400 email inválido; 202 no implica entrega |
| POST `/api/auth/email/verification/confirm` | P | `{"token":"<correo local>"}` | 200 `{"verified":true}` (o false) | 400 faltante; false inválido/vencido/usado |
| POST `/api/auth/login` | P | `{"username":"demo.consulta","password":"<entrada local>"}` | 200 AuthResponse o desafío MFA | 400 entrada; 401 credencial, estado o bloqueo |
| POST `/api/auth/mfa/verify` | P | `{"challengeId":"<UUID>","code":"<6 dígitos>"}` | 200 AuthResponse | 400 DTO; 401 código, expiración, estado o bloqueo |
| POST `/api/auth/mfa/resend` | P | `{"challengeId":"<UUID>"}` | 202 vacío neutral | 400 UUID; 401 si protección impide; fallo SMTP; 202 puede no enviar |
| GET `/api/auth/profile` | JWT | — | 200 UsuarioResponse | 401 JWT; 404 identidad no disponible |
| GET `/api/users/me` | JWT | — | 200 UsuarioResponse | 401/404 |
| PUT `/api/users/me` | JWT | `{"username":"demo.consulta","email":"demo.consulta@example.test"}` | 200 UsuarioResponse | 400/401/404/409 |
| DELETE `/api/users/me` | JWT | — | 204 eliminación lógica propia | 401/404; irreversible por API |
| POST `/api/auth/password/change` | JWT | `{"currentPassword":"<actual>","newPassword":"<nueva>"}` | 204, revoca refresh de todas sus sesiones | 400 incumplimiento, actual errónea, valor repetido o cuenta/credencial no elegible; 401 |
| POST `/api/auth/password/recovery` | P | `{"email":"demo.consulta@example.test"}` | 200 `{"message":"If an eligible account exists, password reset instructions will be sent."}` | 400 DTO. Entrega no operativa: respuesta neutral aun con proveedor no disponible |
| POST `/api/auth/password/reset` | P | `{"token":"<reset legítimo>","newPassword":"<nueva>"}` | 204 con token válido | 400 token inválido, estado o política. Flujo positivo bloqueado por adaptador pendiente |

### Roles y permisos

Los códigos `ROLE_READ`, `ROLE_MANAGE`, `PERMISSION_READ`, `PERMISSION_MANAGE`, `USER_READ`, `USER_ROLE_MANAGE` están definidos en `RbacAuthorities`. Crear entidad exige código máximo 100, nombre máximo 150, descripción opcional máximo 500; el código se normaliza en mayúsculas y debe cumplir `[A-Z][A-Z0-9]*(_[A-Z0-9]+)*`. Actualizar exige `nombre` y `activo` booleano (enviar explícitamente, `false` desactiva); no modifica `code`.

| Método y ruta | Permiso | Ejemplo body | Resultado | Errores frecuentes |
| --- | --- | --- | --- | --- |
| POST `/api/roles` | ROLE_MANAGE | `{"code":"LOCAL_CONSULTA","nombre":"Consulta local","descripcion":"Lectura"}` | 201 RoleResponse | 400/401/403/409 código duplicado |
| GET `/api/roles` | ROLE_READ | — | 200 array roles | 401/403 |
| GET `/api/roles/{id}` | ROLE_READ | — | 200 RoleResponse | 401/403/404 |
| GET `/api/roles/code/{code}` | ROLE_READ | — | 200 RoleResponse | 400/401/403/404 |
| PUT `/api/roles/{id}` | ROLE_MANAGE | `{"nombre":"Consulta local","descripcion":"Actualizado","activo":true}` | 200 RoleResponse | 400/401/403/404 |
| DELETE `/api/roles/{id}` | ROLE_MANAGE | — | 200 RoleResponse con activo=false | 401/403/404 |
| POST `/api/permissions` | PERMISSION_MANAGE | `{"code":"ROLE_READ","nombre":"Lectura de roles","descripcion":"Consulta"}` | 201 PermissionResponse | 400/401/403/409 (ya creado por bootstrap) |
| GET `/api/permissions` | PERMISSION_READ | — | 200 array permisos | 401/403 |
| GET `/api/permissions/{id}` | PERMISSION_READ | — | 200 PermissionResponse | 401/403/404 |
| GET `/api/permissions/code/{code}` | PERMISSION_READ | — | 200 PermissionResponse | 400/401/403/404 |
| PUT `/api/permissions/{id}` | PERMISSION_MANAGE | `{"nombre":"Lectura de roles","descripcion":"Consulta","activo":true}` | 200 PermissionResponse | 400/401/403/404 |
| DELETE `/api/permissions/{id}` | PERMISSION_MANAGE | — | 200 PermissionResponse con activo=false | 401/403/404; impacto en roles vinculados |

### Asignaciones y lectura efectiva

| Método y ruta | Permiso | Body | Resultado | Errores frecuentes |
| --- | --- | --- | --- | --- |
| PUT `/api/roles/{roleId}/permissions/{permissionId}` | PERMISSION_MANAGE | — | 204 asociada | 400 inactivos; 401/403/404/409 |
| DELETE `/api/roles/{roleId}/permissions/{permissionId}` | PERMISSION_MANAGE | — | 204 revocada | 401/403/404 relación inexistente |
| GET `/api/roles/{roleId}/permissions` | PERMISSION_READ | — | 200 array PermissionResponse | 401/403/404 |
| PUT `/api/users/{userId}/roles/{roleId}` | USER_ROLE_MANAGE | — | 204 asignada | 400 rol inactivo/usuario eliminado; 401/403/404/409 |
| DELETE `/api/users/{userId}/roles/{roleId}` | USER_ROLE_MANAGE | — | 204 revocada | 401/403/404 |
| GET `/api/users/{userId}/roles` | USER_READ | — | 200 array RoleResponse | 401/403/404 si usuario inexistente |
| GET `/api/users/{userId}/permissions` | USER_READ | — | 200 array PermissionResponse efectivos | 401/403/404; lista vacía si no hay permisos activos |

Las relaciones tienen restricciones únicas y FK. La desactivación conserva registros y asociaciones, excluyendo sus permisos del cálculo efectivo. Consulte siempre IDs y permiso vigente antes de una mutación.

### Sesiones y refresh

| Método y ruta | Acceso | Body | Resultado | Errores frecuentes |
| --- | --- | --- | --- | --- |
| POST `/api/auth/refresh` | P | `{"refreshToken":"<opaco vigente>"}` (máximo 512 caracteres) | 200 AuthResponse con rotación | 400 DTO; 401 INVALID_REFRESH_TOKEN (desconocido, vencido, revocado o reutilizado) |
| GET `/api/auth/sessions` | JWT | — | 200 array SessionView del sujeto | 401 |
| DELETE `/api/auth/sessions/{sessionId}` | JWT | — | 204 revoca sesión propia; ausente/no propia resulta no-op | 400 UUID inválido; 401 |
| POST `/api/auth/logout` | JWT | `{"refreshToken":"<opaco propio>"}` | 204 revocación propia; ausente/no propio no-op | 400/401 |
| POST `/api/auth/logout-all` | JWT | — | 204 revoca todas las sesiones del sujeto | 401 |

Los errores del servicio usan `ApiError` con `timestamp`, `status`, `error`, `code`, `message`, `path`, `correlationId`; por ejemplo `{"status":401,"code":"INVALID_REFRESH_TOKEN","message":"Refresh token is invalid"}` (fragmento sin campos de metadatos). Gateway puede responder 401/403 con el manejo propio de Spring Security, no asumir el mismo cuerpo. 500 es fallo interno genérico; 504 puede indicar timeout de Gateway. Si un refresh tiene resultado indeterminado, no reintente el token antiguo; limpie la sesión cliente y vuelva a login. La reutilización revoca su familia.

## 6. Capacidades ausentes y alcance

No existe listado general de usuarios (`GET /api/users`), consulta arbitraria de perfil por id, creación administrativa de usuario sin verificación, cambio de estado `ACTIVE/DISABLED` por endpoint, reactivación de borrados, MFA individual por usuario, ni bootstrap HTTP. La API de usuario expone únicamente el perfil propio y relaciones RBAC de usuario objetivo por id. Los estados de bloqueo temporal tienen protección interna; no hay endpoint de desbloqueo administrativo. La cuenta `DISABLED` de laboratorio G4 se preparó con SQL exclusivo de pruebas, lo que no constituye un contrato administrativo. La recuperación de contraseña está limitada por el adaptador de notificación no operativo; no obtenga tokens de recuperación mediante manipulación de tablas. Mailpit permite entregar/verificar correo de identidad y MFA, pero no resuelve esa dependencia. Las pantallas administrativas aún faltan; los mecanismos documentados usan las APIs reales y autorización vigente.
