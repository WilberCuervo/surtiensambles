# 04 — Operación y mantenimiento

Esta guía usa **solo** los nombres del laboratorio manual de [01](01_DESPLIEGUE_LOCAL_MANUAL.md). Ejecutar en Bash Ubuntu WSL, desde `docs/operacion-local`. La administración de la instalación histórica `postgres_auth` y cualquier otro servicio existente queda fuera de esta guía.

## 1. Estado, observabilidad y diagnóstico cotidiano

```bash
docker ps -a --format '{{.Names}} {{.Status}} {{.Ports}}'
docker compose --profile full --profile web ps -a
docker inspect --format '{{.State.Status}} {{if .State.Health}}{{.State.Health.Status}}{{end}}' surti-local-gateway
docker inspect --format '{{.Image}} {{.RestartCount}}' surti-local-auth
docker stats --no-stream surti-local-postgres surti-local-mailpit surti-local-auth surti-local-gateway
docker logs --tail 100 --timestamps surti-local-auth
docker logs --tail 100 --timestamps surti-local-gateway
docker compose --profile full logs -f --tail 50 ms-auth gateway  # Ctrl+C termina seguimiento
docker network ls
docker network inspect --format '{{range .Containers}}{{.Name}} {{end}}' surti-local-net
docker volume ls
docker volume inspect --format '{{.Name}} {{.Driver}}' surti-local-pgdata
docker exec surti-local-postgres pg_isready -U surti_local -d surtiensambles_local
docker exec surti-local-gateway getent hosts ms-auth
docker exec surti-local-auth getent hosts postgres mailpit
curl -fsS http://localhost:8080/actuator/health
curl -sS -o /dev/null -w '%{http_code}\n' -H 'Content-Type: application/json' -d '{}' http://localhost:8080/api/auth/login
```

Si `getent` no estuviera disponible en una imagen base, use `docker network inspect` y la solicitud enrutada de login. Evite `docker inspect` sin `--format`, `docker compose config` sin `--quiet`, volcar el ambiente con `docker exec env` o activar TRACE/wiretap HTTP: mostrarían variables, cuerpos o tokens. Gateway solo registra método, ruta lógica, tiempos y estado; ms-auth incluye `correlationId` y códigos de error. Tome evidencia de fallos con status, fecha y correlación, sin valores de autenticación o datos personales. Revise el estado de la llamada de correo y las dependencias, no imprima OTP.

Health Gateway es público y devuelve estado global sin detalles. El health `ms-auth` requiere Bearer y no se enruta a través del Gateway; en modo híbrido puede consultarlo directamente en 8081 con JWT válido. Docker Compose comprueba health de Gateway y readiness PostgreSQL. La solicitud login inválida HTTP 400 confirma resolución DNS, entrada WebFlux y contrato con `ms-auth`; login válido más lectura de perfil y verificación Flyway comprueban el acceso a DB.

## 2. Detención y actualización

```bash
# Modificación de una configuración o reinicio (solo proyecto local):
docker compose --profile full restart gateway
docker compose --profile full up -d --no-deps --force-recreate ms-auth
docker compose --profile full --profile web stop
docker compose --profile full --profile web up -d --wait --wait-timeout 120
```

Para ejecutar una actualización del JAR, construya y valide con su JDK, prepare los contextos con `bash preparar-contextos.sh` desde este directorio, revise la migración SQL propuesta y el respaldo de DB, y después:

```bash
docker compose --profile full --profile web config --quiet
docker compose --profile full --profile web build ms-auth gateway angular
docker compose --profile full --profile web up -d --wait --wait-timeout 120
docker compose --profile full --profile web ps -a
```

El rebuild incorpora el JAR empaquetado y los archivos Angular versionados en HEAD. Para el entorno manual con `ng serve` omita `angular` y el perfil web. Si se actualiza PostgreSQL dentro de la versión mayor 17, planifique indisponibilidad, respalde, verifique restauración y actualice la imagen deliberadamente. El salto de versión mayor requiere un plan de migración propio aprobado. Los tags del manual son locales; para rollback conserve referencia de imagen anterior (por ejemplo tag con commit) antes de construir una nueva. No vuelva software a una versión anterior si la migración aplicada es incompatible. Flyway conserva historial; corrija con migración versionada hacia adelante. No utilice `repair` o cambios manuales del historial para ocultar un error.

Las operaciones `ps`, `logs`, `inspect --format`, `stats`, `pg_isready`, consultas SELECT y config silencioso son de lectura. `stop`, `start`, `restart`, `up --force-recreate` y reconstruir imágenes afectan disponibilidad; compruebe el proyecto objetivo. `docker compose down -v`, `docker volume rm`, `docker volume prune`, `docker system prune --volumes`, `DROP DATABASE`, `TRUNCATE` y manipular tablas de credenciales son acciones potencialmente destructivas; no se necesitan para resolver errores ordinarios y requieren un plan/autorización específicos. El volumen externo persiste al detener Compose.

## 3. PostgreSQL, Flyway y respaldo

Acceso interactivo al contenedor local:

```bash
docker exec -it surti-local-postgres psql -X -U surti_local -d surtiensambles_local
```

Verifique primero contexto y consulta en una transacción de solo lectura:

```sql
BEGIN READ ONLY;
SELECT current_database(), current_user;
SELECT version, description, success, installed_on
FROM flyway_schema_history ORDER BY installed_rank;
SELECT status, count(*) FROM usuario GROUP BY status ORDER BY status;
SELECT code, nombre, activo FROM rol ORDER BY code;
SELECT code, activo FROM permiso ORDER BY code;
SELECT status, count(*) FROM auth_session GROUP BY status;
SELECT status, count(*) FROM auth_refresh_token GROUP BY status;
COMMIT;
\q
```

En una base vacía se espera Flyway V1–V6. La configuración `baseline-on-migrate=true`, `baseline-version=0` ayuda a migrar esquemas preexistentes, pero exige análisis antes de usar una base histórica. No liste las tablas de credential, hashes de tokens, secretos OTP ni información personal innecesaria. Consulte [operaciones de base](../../ms-auth/docs/DATABASE_OPERATIONS.md) y [modelo](../../ms-auth/docs/DATABASE.md).

### Respaldo de la base local

Un respaldo lógico puede contener datos privados y hashes. Guárdelo en `respaldos/` ignorado por Git, con acceso NTFS exclusivo. No lo adjunte a tickets. Desde WSL:

```bash
umask 077
mkdir -p respaldos
backup="respaldos/surtiensambles_local-$(date +%Y%m%d-%H%M%S).dump"
test ! -e "$backup" || exit 1
docker exec surti-local-postgres pg_dump -U surti_local -d surtiensambles_local -Fc --no-owner --no-acl > "$backup"
test -s "$backup"
sha256sum "$backup" > "$backup.sha256"
docker exec -i surti-local-postgres pg_restore --list < "$backup" > "$backup.list"
```

El dump es consistente para una base individual en funcionamiento. No incluye el resto de clúster ni la configuración de Mailpit, identidades externas o claves. Haga respaldo separado y cifrado de las claves/configuración con la política de secretos del entorno. Registre fecha, DB, versión de PostgreSQL, commit del servicio, checksum e informe de restauración. Evite `docker exec -t` al exportar datos binarios porque la terminal puede alterarlos.

### Restaurar en otra base aislada (nunca sobre la original)

El siguiente procedimiento crea una base adicional, sin destruir datos ni tocar `postgres_auth`. Mantenga el nombre con prefijo `surti_restore_` y compruebe que no existe. Use el respaldo creado en la sesión anterior:

```bash
sha256sum -c "$backup.sha256"
restore_db="surti_restore_$(date +%Y%m%d_%H%M%S)"
docker exec surti-local-postgres createdb -U surti_local "$restore_db"
docker exec -i surti-local-postgres pg_restore -U surti_local -d "$restore_db" \
  --exit-on-error --no-owner --no-acl < "$backup"
docker exec surti-local-postgres psql -X -U surti_local -d "$restore_db" \
  -c 'SELECT current_database(), count(*) FROM flyway_schema_history WHERE success;'
```

Contraste el historial, recuentos agregados y consistencia con la fuente. Para probar una aplicación sobre la copia, use una configuración local y puertos distintos, claves y credenciales de ese laboratorio; nunca apunte el Gateway productivo a la restauración. El procedimiento deja la copia disponible para revisar. Su retirada posterior exige identificar explícitamente esa base y autorizar la eliminación; no borre volumen para resolver un problema.

## 4. Solución de problemas

| Síntoma | Comprobación segura | Acción razonable |
| --- | --- | --- |
| Puerto ocupado al arrancar | PowerShell `Get-NetTCPConnection -State Listen -LocalPort 4200,8080,8081,55433,18026,11025`; Docker `docker ps` | Identificar PID/contenedor propietario. Detener únicamente instancia propia duplicada; si cambia puerto de Gateway, actualizar también el frontend (futura configuración/compilación). |
| WSL o Docker no responde | `wsl.exe --list --verbose`; `wsl.exe -d Ubuntu -- docker ps`; iniciar Ubuntu; revisar servicio Docker | Mantener WSL activo durante pruebas si se suspende. No apagar instalaciones existentes indiscriminadamente. |
| R2DBC/JDBC/Flyway no conecta | `pg_isready`, logs acotados, nombres de red y DB, `getent hosts postgres` | Docker: `DB_HOST=postgres`, puerto 5432; IDEA: localhost:55433. Revisar usuario y contraseña locales sin imprimir; Flyway y R2DBC deben apuntar a la misma DB. |
| DB ya inicializada y contraseña nueva no funciona | Revisar volumen y contexto actual | El archivo `.env` no modifica las credenciales persistidas. Usar configuración original o plan autorizado de rotación. |
| JWT válido aparentemente rechazado HTTP 401 | Hora del sistema, `iss/aud`, formato claves, expiración y mismo par RSA | Comparar igualdad con el comando del manual 01, verificar SHA/time sin compartir JWT. Gateway exige RS256 y expiración estricta; reautenticar si vencido. |
| Gateway no arranca: clave RSA inválida | Validación `openssl pkey -check`, `-pubcheck`; igualdad Base64 sin mostrar valores | PKCS#8 DER para privada, SPKI DER para pública, Base64 de una línea y mínimo 2048 bits; privada exclusiva de ms-auth. |
| HTTP 403 de roles | Consultar perfil con ese JWT y permisos efectivos como admin; comprobar role activo y relación | Usar autoridad exacta aprobada, obtener JWT nuevo tras asignación. 403 no implica sesión inválida. |
| Error CORS en navegador | Preflight de la colección, `Origin`, URL de Gateway | Configurar `GATEWAY_ALLOWED_ORIGINS` con origen exacto, sin comodín; recrear Gateway propio. No añadir CORS duplicado en ms-auth ni desactivar seguridad. |
| 500/503/504 o login no disponible | `docker compose ps`, logs acotados y login `{}`; resolución DNS, tiempos | Recuperar dependencia local y revisar timeouts; no reintentar refresh de forma automática. |
| No llega correo local | Estado de Mailpit, `MAIL_ENABLED`, `MAIL_HOST=mailpit`/localhost, puerto 1025/11025, STARTTLS false en local | Solicitar nueva verificación, comprobar destinatario/asunto en bandeja. Recovery de password no tiene adaptador operativo y el 200 es neutral. |
| MFA no aparece o falla | `MFA_ENABLED` efectivo, pepper >=32 caracteres, cuenta verificada, mensaje del desafío vigente, duración/intentos | Recrear solo ms-auth local tras cambio de variable. Solicitar reenvío si procede; evitar reusar códigos o superar intentos. |
| Red Docker/DNS incorrecta | `docker network inspect --format '{{range .Containers}}{{.Name}} {{end}}' surti-local-net`; `getent hosts ms-auth` | Todos los contenedores deben estar en surti-local-net; Gateway resuelve alias ms-auth, auth resuelve postgres/mailpit. No usar localhost para destinos de otro contenedor. |
| Angular no conecta a Gateway | DevTools Network, host 8080, CORS, health | El frontend tiene `gatewayBaseUrl` en build; mantener host/puerto previsto. No añadir logs de Authorization. |

La guía remota se desarrolla en [manual 05](05_PREPARACION_DESPLIEGUE_REMOTO.md).
