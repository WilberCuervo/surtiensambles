# Laboratorio local de `ms-auth`

## Propósito y alcance

Este laboratorio permite ejecutar solicitudes manuales con Postman y contrastarlas con controladores, logs y PostgreSQL. Las solicitudes solo cubren rutas observadas en el código. Una respuesta HTTP satisfactoria prueba el comportamiento visible de ese endpoint; por sí sola no prueba no bloqueo, backpressure ni corrección ante carreras.

El laboratorio no crea roles iniciales, no migra ni borra bases, no borra usuarios y no altera la seguridad. La colección omite deliberadamente `DELETE /api/users/me`. Usa únicamente una base local aislada y cuentas/roles de prueba. No ejecutes pasos de escritura contra una base compartida.

## Diagnóstico de la implementación observada

- API WebFlux en `infrastructure/entrypoints/reactiveweb/controller`; las rutas y permisos exactos están en [MATRIZ_CASOS_PRUEBA.md](MATRIZ_CASOS_PRUEBA.md) y en los controladores.
- PostgreSQL de peticiones por R2DBC. Flyway usa JDBC durante el arranque. Hay migraciones V1–V6; revisar su historial real al probar una base dedicada.
- Actuator está en las dependencias y Spring expone un endpoint bajo `/actuator`. `SecurityConfig` deja cualquier ruta no incluida en la lista pública como autenticada, así que `/actuator/health` requiere JWT. Sin token, espera 401; después de login, la solicitud 03.7 debe dar 200/UP si los indicadores (incluido PostgreSQL) están sanos. El arranque en pruebas no equivale a una verificación HTTP contra un proceso local.
- El registro crea la cuenta como `PENDING_VERIFICATION`. `MAIL_ENABLED` es `false` por defecto. La solicitud de verificación conserva el error de entrega en auditoría, pero responde de forma neutral y no retorna el token; sin correo accesible o activación controlada de una cuenta local, el login y el flujo integral quedan bloqueados.
- `auth.mfa.enabled` es `false` por defecto. Para probar login MFA hace falta habilitarlo, configurar `OTP_PEPPER` (32+ caracteres secreto) y un proveedor de correo capturable.
- Recuperación de contraseña tiene token de un solo uso en persistencia, pero el adapter de entrega es `UnavailablePasswordResetNotificationAdapter`; el caso de uso absorbe el error de entrega y el API devuelve respuesta neutral. No se puede obtener el token por una ruta soportada, por lo que el reset integral queda bloqueado.
- El primer operador RBAC no se crea automáticamente. Las rutas protegidas por permisos requieren una cuenta operador y permisos provisionados por procedimiento DBA controlado; no hay endpoint de bootstrap. Sin ese setup, las operaciones de gestión deben responder 403 con un JWT válido sin el permiso.
- La verificación de correo, MFA, refresh concurrente y Flyway no se han verificado contra un PostgreSQL local en esta ejecución. Las pruebas PostgreSQL existentes son opt-in con `MSAUTH_PG_IT=true` y se omiten en la línea base actual.

## Fase 0: preparar el entorno

### Prerrequisitos

Desde PowerShell en `ms-auth`:

```powershell
java -version
.\mvnw.cmd -version
docker --version
docker compose version
psql --version
```

Docker y `psql` solo hacen falta para las fases con infraestructura local. Antes de iniciar contenedores, identifica si el servicio/puerto/volumen ya existe y confirma que es un entorno descartable dedicado a estas pruebas. `docker-compose.yml` declara PostgreSQL 17, el contenedor `postgres_auth` y el volumen persistente `postgres_data`. No uses `docker compose down -v`, `clean`, `reset`, ni comandos de restauración sobre datos compartidos.

El Compose espera variables `DB_USER`, `DB_PASSWORD`, y claves/configuración JWT; no lee valores desde este documento. No abras ni pegues `.env`. Si vas a usar Compose, completa las variables localmente fuera de Git y verifica los valores sin imprimirlos antes de arrancar solo PostgreSQL:

```powershell
docker compose up -d postgres
docker compose ps postgres
docker compose logs --tail 100 postgres
```

El servicio Maven corre en el host y usa `DB_HOST=localhost`; el perfil Docker usa host `postgres`. No arranques una aplicación con migraciones contra una base que no hayas identificado como aislada. Flyway corre al inicio y puede alterar su esquema.

### Claves locales efímeras para JWT

La aplicación exige una pareja RSA y propiedades JWT, incluso cuando solo se prueba localmente. Si no tienes OpenSSL, prepara las claves en WSL u otro entorno local seguro. Mantén DER y secretos fuera del repositorio:

```powershell
$labKeyDir = Join-Path $env:TEMP 'ms-auth-local-lab'
New-Item -ItemType Directory -Force -Path $labKeyDir | Out-Null
openssl genpkey -algorithm RSA -pkeyopt rsa_keygen_bits:2048 -out "$labKeyDir\private.pem"
openssl pkey -in "$labKeyDir\private.pem" -pubout -out "$labKeyDir\public.pem"
openssl pkcs8 -topk8 -nocrypt -in "$labKeyDir\private.pem" -outform DER -out "$labKeyDir\private.der"
openssl pkey -pubin -in "$labKeyDir\public.pem" -outform DER -out "$labKeyDir\public.der"
$env:JWT_PRIVATE_KEY_BASE64 = [Convert]::ToBase64String([IO.File]::ReadAllBytes("$labKeyDir\private.der"))
$env:JWT_PUBLIC_KEY_BASE64 = [Convert]::ToBase64String([IO.File]::ReadAllBytes("$labKeyDir\public.der"))
$env:JWT_ISSUER = 'ms-auth-local'
$env:JWT_AUDIENCE = 'surtiensambles-local'
$env:JWT_ALGORITHM = 'RS256'
$env:JWT_ACCESS_TTL_SECONDS = '300'
$env:SESSION_ABSOLUTE_TTL_DAYS = '1'
$env:SESSION_REFRESH_TOKEN_TTL_DAYS = '1'
```

Configura `DB_HOST`, `DB_PORT`, `DB_NAME`, `DB_USER`, `DB_PASSWORD` para la base local dedicada en la sesión actual. Nunca guardes valores reales ni claves generadas en Postman exportado, archivos versionados o capturas.

### Iniciar y observar

Con PostgreSQL dedicado listo y variables presentes:

```powershell
.\mvnw.cmd spring-boot:run
```

Espera el mensaje de inicio, revisa que Flyway haya completado y que R2DBC haya conectado. No asumas éxito por el proceso vivo: busca errores `Flyway`, conexión, binding de propiedades o JWT. En otra consola:

```powershell
Invoke-RestMethod http://localhost:8081/actuator/health -Headers @{ Authorization = "Bearer $env:MSAUTH_ACCESS_TOKEN" }
```

Respuesta esperada con JWT válido: HTTP 200 y estado `UP`. Sin token, HTTP 401 confirma que la ruta está protegida, no que el health esté bien. Si responde 503/down, revisa los indicadores, puerto y DB. No deshabilites Flyway ni cambies rutas para avanzar.

### Registrar evidencia sin secretos

Anota fecha/hora, versión de Java/PostgreSQL, hash/versión del commit local si aplica, endpoint, status, `code`, `correlationId`, filas afectadas y estado final. No adjuntes `Authorization`, JWT, refresh token, password, OTP, llave, correo real, `password_hash`, `token_hash`, `otp_hash` ni cadenas de conexión.

Consultas de solo lectura, dentro de `psql` conectado explícitamente a la base del laboratorio:

```sql
SELECT id, username, email, status, email_verified_at, created_at
FROM usuario WHERE username = '<testUsername>';

SELECT user_id, status, password_changed_at
FROM credential WHERE user_id = <registeredUserId>;

SELECT id, status, created_at, expires_at, revoked_at, revocation_reason
FROM auth_session WHERE user_id = <registeredUserId> ORDER BY created_at DESC;

SELECT session_id, family_id, status, expires_at, consumed_at, revoked_at,
       (replaced_by_hash IS NOT NULL) AS has_replacement
FROM auth_refresh_token
WHERE session_id IN (SELECT id FROM auth_session WHERE user_id = <registeredUserId>);

SELECT u.username, r.code AS role_code, p.code AS permission_code
FROM usuario u
JOIN usuario_rol ur ON ur.usuario_id = u.id
JOIN rol r ON r.id = ur.rol_id
LEFT JOIN rol_permiso rp ON rp.rol_id = r.id
LEFT JOIN permiso p ON p.id = rp.permiso_id
WHERE u.id = <registeredUserId>;

SELECT user_id, failed_attempts, locked_until, updated_at
FROM auth_account_protection WHERE user_id = <registeredUserId>;
```

Nunca consultes/compartas columnas de hash para demostrar que el token se almacenó cifrado. `has_replacement` demuestra solo que hay una referencia; inspecciona status/fechas y el código del adaptador para determinar el resultado.

### Bloqueo local de verificación de correo

El registro queda pendiente hasta verificar el email. Con entrega de correo configurada, lee el token del buzón local y prueba la confirmación. Sin ella, no hay forma por API de recuperar el token generado. Para continuar únicamente en una base descartable, un DBA puede activar **solo el usuario ficticio del laboratorio** con una transacción auditada y comparar el `id`/username antes de confirmar:

```sql
BEGIN;
UPDATE usuario
SET status = 'ACTIVE', email_verified_at = CURRENT_TIMESTAMP, updated_at = CURRENT_TIMESTAMP
WHERE id = <registeredUserId>
  AND username = '<testUsername>'
  AND status = 'PENDING_VERIFICATION'
  AND email_verified_at IS NULL
RETURNING id, username, status, email_verified_at;
-- Confirma que RETURNING devuelve exactamente la identidad local esperada.
-- COMMIT; si no coincide exactamente, ejecuta ROLLBACK.
```

Esto solo habilita pruebas locales posteriores; no prueba el endpoint de verificación ni es procedimiento de producción. No lo ejecutes en datos compartidos.

## Fase 1: persistencia y validaciones básicas

Importa ambos JSON de `postman/`, elige `ms-auth local seguro` y completa `baseUrl`, `testUsername`, `testEmail`, `testPassword`, `updatedUsername`, `updatedEmail` y `newTestPassword` localmente. Para RBAC completa también `adminUsername`/`adminPassword` con una cuenta administradora local provisionada. `adminAccessToken` es distinto de `accessToken` del usuario de prueba; 02.0 lo guarda automáticamente. Usa email `.test` y passwords ficticios. Cambia `roleCode`/`permissionCode` a códigos nuevos si repites la fase sobre la misma base. No exportes el entorno una vez que tenga secretos.

Ejecuta `00.1`, `01.1`, `01.2` y `01.3` en ese orden. La colección guarda `registeredUserId` del response `UsuarioResponse`. Comprueba la fila `usuario` y que `credential` tenga una fila para esa identidad; no selecciones `password_hash`. La repetición de registro debe ser 409 `IDENTITY_ALREADY_EXISTS`. Body inválido debe ser 400 `INVALID_INPUT`.

## Fase 2: usuario, roles y permisos

Las lecturas/actualización de `/api/users/me` están al final de la colección de Fase 3 (`03.8` y `03.9`) y usan el token del usuario propio. El ID de usuario proviene del subject, no de headers o body. La consulta de RBAC de otra identidad requiere `USER_READ`; cambios de roles/relaciones requieren los permisos concretos de la matriz. Las solicitudes de RBAC de Fase 2 usan `adminAccessToken`, no el token del usuario de prueba.

No hay catálogo seed ni bootstrap. Para ejecutar solicitudes positivas de administración, usa una cuenta de prueba preparada por DBA en la base aislada, con aprobación/procedimiento operativo local. Ejecuta `02.0` para guardar su JWT en `adminAccessToken`. Un usuario nuevo sin permisos debe obtener 403; no intentes saltarlo con `X-Permissions`, body, query string o tokens fabricados.

DELETE de roles/permisos es desactivación lógica; DELETE de vínculos revoca solo la asociación. La colección no contiene la baja de usuario porque modifica el estado de identidad y no se necesita para el flujo principal.

## Fase 3: autenticación y JWT

Primero habilita el usuario para login según el bloque de verificación anterior. Ejecuta `03.1` y espera 401 con `INVALID_CREDENTIALS`, sin distinguir usuario inexistente de password erróneo. Ejecuta `03.2`; si `MFA_ENABLED=false`, el contrato `AuthResponse` devuelve `token`, `refreshToken`, `sessionId` y expiraciones. Si MFA está habilitado, `mfaRequired`/`challengeId` conducen a Fase 5 y aún no habrá token de acceso.

La protección por intentos está implementada en `AccountProtectionService` y V6. Para verificarla, usa al final un usuario activo ficticio: repite el intento inválido de 06.6 hasta `AUTH_MAX_FAILED_ATTEMPTS` (default 5), luego prueba el password correcto en 06.7; se espera el mismo 401 durante `AUTH_LOCK_DURATION_SECONDS` (default 900). Comprueba `failed_attempts`/`locked_until` con SELECT. Esto bloquea la identidad temporalmente y no debe ejecutarse con operadores o cuentas compartidas.

`JwtService` firma RS256 y valida algoritmo, firma, issuer, audience, timestamps, subject, jti y claim `permissions`. TTL permitido es 1–900 s. Comprueba los claims decodificando un token solo localmente sin copiarlo a evidencia. Para expiración, usa TTL de 1 segundo en un proceso/lab aislado, login y espera hasta pasada `expiresAt`; no modifiques el token. Prueba ausencia y token malformado con la colección.

## Fase 4: sesiones y refresh

La colección copia `refreshToken` a `previousRefreshToken` al ejecutar `04.2` y reemplaza el valor con la respuesta. Verifica en DB que el token anterior quedó `CONSUMED`, el nuevo es `ACTIVE` y la fila guarda solo SHA-256 hex. Prueba replay del anterior con `04.3`; el caso de uso está diseñado para revocar la familia ante estado `CONSUMED`, por lo que el token nuevo debe dejar de renovar. `04.6` crea otra sesión; `04.7` prueba `POST /api/auth/logout` y `04.8` comprueba el rechazo del refresh revocado. `04.4` y `04.5` cubren revocación por UUID y global.

El JWT de acceso es stateless: logout/revocación de refresh no lo invalida de inmediato; puede seguir aceptándose hasta `exp`. `PostgresRefreshRotationConcurrencyTest` valida opt-in la semántica SQL con locks en un schema aislado, pero no invoca `SessionService` a través de R2DBC; esa carrera end-to-end sigue pendiente.

## Fase 5: recuperación, verificación de correo y MFA

- Recovery para email desconocido y conocido responde con mensaje neutral. Para email conocido se guarda digest pero el adapter de envío no está disponible; el error se absorbe. La API no devuelve token: el reset completo está bloqueado sin un adapter/canal real.
- Verificación email: `POST /api/auth/email/verification` responde 202 y el error del adapter se registra como fallo de entrega; token no se retorna. Sin correo capturable, la confirmación válida no se puede hacer. Token inválido puede comprobarse con `verified:false`.
- MFA: para un flujo real habilita `MFA_ENABLED=true` y `OTP_PEPPER` únicamente local; configura correo de prueba. Un login exitoso entrega challenge y el código debe recibirse por ese canal. No busques OTP en logs ni base; solo hay digest. SMS no está implementado.
- Cambio de contraseña requiere token vigente y contraseña actual; el use case exige al menos 12 caracteres y un máximo de 72 bytes UTF-8. Ejecuta 05.8 al final, con cuenta descartable, y comprueba sesiones revocadas. No cambies passwords de usuarios compartidos.

## Fase 6: seguridad y respuestas negativas

Prueba rutas protegidas sin Authorization (401 `UNAUTHORIZED`), JWT inválido/expirado (401), token válido sin permiso (403), token sin permiso acompañado de `X-Permissions` (continúa 403), IDs inexistentes (404/400 según operación), body malformado (400) y registro duplicado (409). Para comprobar aislamiento entre usuarios, crea dos usuarios de laboratorio y usa exclusivamente IDs generados allí.

`ApiError` expone timestamp/status/error/code/message/path/correlationId; nunca debe incluir contraseñas, JWT, refresh token, OTP, llave ni hash. Revisa logs para comprobar que el error inesperado registra tipo de excepción y correlación, no el body secreto.

## Fase 7: flujo integral manual

1. Base aislada sana y migraciones V1–V6 completas.
2. Registrar una cuenta ficticia; comprobar fila y hash de credencial mediante existencia/status únicamente.
3. Verificar por correo real local, o activar solo esa fila con la excepción DBA local documentada.
4. Provisionar operador de prueba y RBAC mediante procedimiento controlado; asignar al usuario de laboratorio los permisos requeridos.
5. Login; guardar JWT, refresh token y sessionId.
6. Consultar perfil propio y una operación RBAC permitida; repetir otra con permiso ausente y confirmar 403.
7. Renovar refresh; confirmar la rotación persistida; reusar anterior y confirmar rechazo/revocación de familia.
8. Crear una nueva sesión y hacer logout/revocación; confirmar rechazo del refresh revocado. Recordar que el access JWT ya emitido conserva validez hasta expirar.

Registra cada paso en [RESULTADOS_PRUEBAS.md](RESULTADOS_PRUEBAS.md). No marques un paso como aprobado si solo compiló o si no comprobaste la respuesta y la persistencia esperada.

## Reactividad: qué comprueba cada herramienta

Las solicitudes Postman y las pruebas `WebTestClient` comprueban el contrato HTTP (status/body/seguridad). Las pruebas `StepVerifier` comprueban señales Reactor (next/complete/error/cancelación/timing según assertions); ninguna por sí sola demuestra que no hubo bloqueo en el event loop. `DomainArchitectureTest` comprueba límites de dependencias, no ejecución reactiva.

La inspección de producción encontró cero `.block()`, `.blockFirst()`, `.blockLast()` y `Thread.sleep()` en `src/main/java`. BCrypt y SMTP se desplazan a `Schedulers.boundedElastic`; Flyway/JDBC corre en startup fuera de la petición; acceso de negocio usa repositorios R2DBC. `JwtService.verify` usa `Mono.fromCallable` pero no un scheduler dedicado; esto es trabajo criptográfico síncrono/CPU, no I/O bloqueante demostrado, y debe medirse antes de cambiarlo. No hay BlockHound en dependencias; se difiere su incorporación porque requiere configuración JVM de pruebas y no es necesario para una primera corrida manual. No se ejecutaron pruebas de cancelación, backpressure, timeout/carga ni concurrencia del flujo R2DBC de refresh.

La línea base automatizada se registra en [RESULTADOS_PRUEBAS.md](RESULTADOS_PRUEBAS.md). Corrige/documenta las fallas allí antes de considerar la suite aprobada; no cambies lógica productiva para silenciar una prueba.
