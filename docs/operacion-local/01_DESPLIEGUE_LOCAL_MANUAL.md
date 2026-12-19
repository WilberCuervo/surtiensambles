# 01 — Despliegue local manual

Los procedimientos parten de `C:\proyectos\gitproyectos\surtiensambles`. En Ubuntu WSL el mismo directorio es `/mnt/c/proyectos/gitproyectos/surtiensambles`. Use una instalación de desarrollo aislada con datos persistentes; no ejecute los comandos contra `postgres_auth` ni sobre el proyecto de pruebas G4.

## 1. Requisitos y preparación

En PowerShell, desde la raíz:

```powershell
Get-ChildItem 'C:\Program Files\Java' -Directory | Select-Object Name
& 'C:\Program Files\Java\jdk-21.0.10\bin\java.exe' -version
& 'C:\Program Files\Java\jdk-25.0.5.0.3\bin\java.exe' -version
node --version
npm.cmd --version
mvn.cmd --version
wsl.exe --list --verbose
wsl.exe -d Ubuntu -- docker version
wsl.exe -d Ubuntu -- docker compose version
wsl.exe -d Ubuntu -- docker ps -a --format '{{.Names}} {{.Status}} {{.Ports}}'
wsl.exe -d Ubuntu -- docker network ls
wsl.exe -d Ubuntu -- docker volume ls
Get-NetTCPConnection -State Listen -LocalPort 4200,8080,8081,55433,18026,11025 -ErrorAction SilentlyContinue | Select-Object LocalAddress,LocalPort,OwningProcess
```

Desde `ms-auth`, ejecute `.\mvnw.cmd --version` tras seleccionar JDK 21. Desde `front-embargos` ejecute `npm.cmd ci` y `& .\node_modules\.bin\ng.cmd version`. La CLI del proyecto es Angular 19; para su Dockerfile se usa Node 20 Alpine. WSL requiere además `openssl`, `python3`, `git`, `curl` y `tar` (`command -v openssl python3 git curl tar`). Para ejemplos Bash JSON se utiliza `jq` (`jq --version`). Si faltan, instálelos en Ubuntu mediante `sudo apt install openssl python3 git curl tar jq` según disponibilidad.

Use una terminal de PowerShell diferente por JDK, o guarde `$anteriorJava=$env:JAVA_HOME` y `$anteriorPath=$env:Path`, configure variables del proceso y al terminar restaure `$env:JAVA_HOME=$anteriorJava` y `$env:Path=$anteriorPath`. No use `setx` para esta tarea. Ajuste las rutas de JDK si las versiones instaladas difieren. El Gateway tiene POM `java.version=25`, sin wrapper localizado; utiliza Maven instalado.

El laboratorio manual utiliza 4200, 8080, 55433, 18026 y 11025. El puerto 8081 se usa solamente con `ms-auth` ejecutado desde IntelliJ. Si identifica un puerto ocupado, determine el propietario antes de iniciar; no detenga procesos existentes sin identificar su función. Angular tiene la URL del Gateway incorporada en la compilación (`localhost:8080`), por lo que conviene liberar el 8080 legítimamente antes de usar el laboratorio. No arranque G4 simultáneamente porque comparte el puerto 8080.

## 2. Variables de entorno reales

Las fuentes son [`ms-auth/.env.example`](../../ms-auth/.env.example), [`application.yaml`](../../ms-auth/src/main/resources/application.yaml), [`application-docker.yaml`](../../ms-auth/src/main/resources/application-docker.yaml), [`Gateway .env.example`](../../ms-gateway-em/.env.example), [`application.yml`](../../ms-gateway-em/src/main/resources/application.yml), [`application-docker.yml`](../../ms-gateway-em/src/main/resources/application-docker.yml) y `compose.yaml` de cada componente.

En las tablas, `Sí` significa que debe proporcionarse un valor válido, `cond.` significa obligatorio cuando se activa esa capacidad, y `—` significa ausencia de predeterminado real. Los ejemplos entre `< >` son marcadores, nunca valores funcionales. El Compose documental utiliza archivos independientes para mantener la clave privada dentro de `ms-auth`.

### PostgreSQL y autenticación

| Variable | Componente y finalidad | Oblig. | Predeterminado | Ejemplo local | Sensible |
| --- | --- | --- | --- | --- | --- |
| `POSTGRES_DB` | Imagen PostgreSQL, base inicial | Sí para este manual | DB del usuario de imagen | `surtiensambles_local` | No |
| `POSTGRES_USER` | Imagen PostgreSQL, usuario inicial | Sí | postgres | `surti_local` | No |
| `POSTGRES_PASSWORD` | Imagen PostgreSQL, contraseña inicial | Sí | — | `<generada>` | Sí |
| `DB_HOST` | ms-auth, host JDBC/R2DBC | Cond. Docker | localhost (local) | postgres / localhost (IDE) | No |
| `DB_PORT` | ms-auth, puerto del servidor DB | No | 5432 | 5432 / 55433 (IDE) | No |
| `DB_NAME` | ms-auth, base de datos | No | authdb | surtiensambles_local | No |
| `DB_USER` | ms-auth, usuario conexión | Sí | — | surti_local | No |
| `DB_PASSWORD` | ms-auth, misma contraseña de PostgreSQL | Sí | — | `<generada>` | Sí |
| `SPRING_PROFILES_ACTIVE` | ms-auth/Gateway, perfil | No | default | docker (contenedor) | No |
| `JWT_ISSUER` | ms-auth/Gateway, emisor exacto | Sí | — | surtiensambles-local | No |
| `JWT_AUDIENCE` | ms-auth/Gateway, audiencia exacta | Sí | — | surtiensambles-erp-local | No |
| `JWT_ALGORITHM` | ms-auth firma JWT | Sí | — | RS256 | No |
| `JWT_PRIVATE_KEY_BASE64` | ms-auth, PKCS#8 DER Base64 | Sí | — | `<clave privada generada>` | Sí |
| `JWT_PUBLIC_KEY_BASE64` | ms-auth/Gateway, X.509 SPKI DER Base64 | Sí | — | `<clave pública generada>` | No, integridad crítica |
| `JWT_ACCESS_TTL_SECONDS` | ms-auth, TTL access token de 1–900 s | Sí | — | 300 | No |
| `SESSION_ABSOLUTE_TTL_DAYS` | ms-auth, sesión de 1–365 días | Sí | — | 30 | No |
| `SESSION_REFRESH_TOKEN_TTL_DAYS` | ms-auth, familia de refresh (1 a TTL absoluto) | Sí | — | 7 | No |
| `AUTH_MAX_FAILED_ATTEMPTS` | ms-auth, límite de fallos consecutivos | No | 5 | 5 | No |
| `AUTH_LOCK_DURATION_SECONDS` | ms-auth, duración del bloqueo (positiva) | No | 900 | 900 | No |

`POSTGRES_*` se aplica al inicializar un volumen vacío. Cambiar estos valores posteriormente en el archivo no cambia las credenciales ni la base ya persistida. El puerto del proceso de `ms-auth` es 8081 en ambos perfiles. Flyway utiliza JDBC al arrancar y el acceso de negocio utiliza R2DBC. No configure DDL automático.

### Correo y MFA de ms-auth

| Variable | Finalidad | Oblig. | Predeterminado | Ejemplo Mailpit | Sensible |
| --- | --- | --- | --- | --- | --- |
| `MAIL_ENABLED` | Habilita notificaciones | Cond. verificación/MFA | false | true | No |
| `MAIL_HOST` | SMTP | Cond. | localhost | mailpit / localhost (IDE) | No |
| `MAIL_PORT` | Puerto SMTP | Cond. | 25 | 1025 / 11025 (IDE) | No |
| `MAIL_USERNAME` | Usuario SMTP | Cond. proveedor con autenticación | vacío | vacío | Sí si real |
| `MAIL_PASSWORD` | Contraseña SMTP | Cond. proveedor con autenticación | vacío | vacío | Sí |
| `MAIL_FROM` | Remitente | No | no-reply@example.invalid | auth@example.test | No |
| `MAIL_SMTP_AUTH` | Autenticación SMTP | No | false | false | No |
| `MAIL_STARTTLS` | STARTTLS | No | true | false (solo local) | No |
| `MAIL_SSL` | SSL SMTP | No | false | false (solo local) | No |
| `MAIL_CONNECTION_TIMEOUT_MS` | Conexión SMTP | No | 5000 | 5000 | No |
| `MAIL_READ_TIMEOUT_MS` | Lectura SMTP | No | 5000 | 5000 | No |
| `MAIL_WRITE_TIMEOUT_MS` | Escritura SMTP | No | 5000 | 5000 | No |
| `EMAIL_VERIFICATION_BASE_URL` | URL opcional para enlace de confirmación | No | vacío | vacío (token en mensaje) | No |
| `EMAIL_VERIFICATION_TTL_SECONDS` | Expiración de verificación | No | 86400 | 86400 | No |
| `MFA_ENABLED` | Interruptor global MFA | No | false | false, activar para prueba | No |
| `OTP_PEPPER` | Secreto HMAC OTP, mínimo 32 caracteres con MFA | Cond. | vacío (pepper efímero si MFA apagado) | `<hex aleatorio>` | Sí |
| `MFA_OTP_TTL_SECONDS` | Duración desafío | No | 300 | 300 | No |
| `MFA_MAX_ATTEMPTS` | Máximo intentos por desafío | No | 5 | 5 | No |
| `MFA_MAX_RESENDS` | Máximo de reenvíos | No | 3 | 3 | No |

Mailpit captura mensajes localmente. La configuración de la imagen usada en G4 (`axllent/mailpit:v1.27`) funciona sin variables de entorno adicionales ni relay SMTP. Usa SMTP 1025 y web/API 8025 dentro del contenedor. Los puertos 11025 y 18026 se publican en loopback para IntelliJ y consulta del navegador. Mantenga `MAIL_HOST=mailpit` en Docker; el modo híbrido usa exclusivamente `localhost:11025`.

### Gateway y frontend

| Variable/propiedad | Componente y finalidad | Oblig. | Predeterminado | Ejemplo | Sensible |
| --- | --- | --- | --- | --- | --- |
| `GATEWAY_PORT` | Gateway, puerto Java (Compose original lo fija a 8080 internamente) | No | 8080 | 8080 | No |
| `MS_AUTH_BASE_URL` | Gateway, URL destino | No | localhost:8081 / ms-auth:8081 Docker, con `http://` | http://ms-auth:8081 | No |
| `GATEWAY_ALLOWED_ORIGINS` | Gateway, orígenes CORS exactos separados por comas | No | http://localhost:4200 | http://localhost:4200,http://127.0.0.1:4200 | No |
| `GATEWAY_CONNECT_TIMEOUT_MS` | Gateway, conexión | No | 2000 | 2000 | No |
| `GATEWAY_RESPONSE_TIMEOUT` | Gateway, espera de respuesta | No | 10s | 10s | No |
| `GATEWAY_AUTH_NETWORK` | Compose original Gateway, red externa | No | ms-auth_default | surti-local-net | No |
| `JAVA_OPTS` | Dockerfiles Java, opciones JVM | No | vacío | vacío | No, evitar secretos aquí |
| `gatewayBaseUrl` | Angular, `environment.ts` y `environment.production.ts` | Compilación | http://localhost:8080 | mismo | No |
| `authApiPath` | Angular, prefijo API real | Compilación | /api/auth | mismo | No |
| `idleTimeoutMs` | Angular, configuración existente del servicio idle | Compilación | 60000 | mismo | No |
| `production` | Angular, propiedad de ambiente | Compilación | true en ambos archivos observados | mismo | No |

Angular no lee secretos ni variables de entorno de contenedor para definir `gatewayBaseUrl`. El Dockerfile usa la compilación `production` y Nginx sirve la SPA en 80. `localhost` se resuelve en el navegador del propietario, por eso el Gateway publicado localmente debe estar en 8080. La propiedad `idleTimeoutMs` no representa el TTL de JWT ni una certificación de timeout por inactividad. Los demás campos heredados de `environment` corresponden a módulos fuera del MVP, sin rutas activas de negocio en el Gateway actual.

## 3. Preparar claves y archivos locales

En Bash WSL, desde la raíz, ejecute una vez:

```bash
cd /mnt/c/proyectos/gitproyectos/surtiensambles
bash docs/operacion-local/preparar-entorno.sh
```

El script crea archivos exclusivos `.env.auth`, `.env.gateway` y `.env.postgres` a partir de los ejemplos versionados y valores del manual. Comprueba que no existan claves o archivos de configuración anteriores. No sobrescribe ni imprime secretos. Use estos archivos exclusivamente en este laboratorio. No copie `ms-auth/.env` existente ni lea sus valores en terminal. Conserve los archivos entre ejecuciones; si necesita claves nuevas, defina un procedimiento de rotación controlado.

Operaciones RSA equivalentes que realiza el script (en una ubicación nueva con permisos restringidos):

```bash
umask 077
mkdir -p .secrets
test ! -e .secrets/private.pem && test ! -e .secrets/public.pem || exit 1
openssl genpkey -algorithm RSA -pkeyopt rsa_keygen_bits:2048 -out .secrets/private.pem
openssl pkey -in .secrets/private.pem -pubout -out .secrets/public.pem
export JWT_PRIVATE_KEY_BASE64=$(openssl pkcs8 -topk8 -nocrypt -in .secrets/private.pem -outform DER | base64 -w0)
export JWT_PUBLIC_KEY_BASE64=$(openssl pkey -in .secrets/private.pem -pubout -outform DER | base64 -w0)
openssl pkey -in .secrets/private.pem -check -noout
openssl pkey -pubin -in .secrets/public.pem -pubcheck -noout
```

La clave privada es PKCS#8 DER, la pública X.509 SubjectPublicKeyInfo DER; el texto Base64 debe quedar en una sola línea. Configure la privada únicamente en `.env.auth`; comparta la pública y los mismos `JWT_ISSUER` y `JWT_AUDIENCE` en `.env.gateway`. Si ejecuta los comandos RSA manualmente, tras completar los archivos ejecute `unset JWT_PRIVATE_KEY_BASE64 JWT_PUBLIC_KEY_BASE64`. Mantenga permisos de lectura limitados al propietario y revise ACL de Windows (`icacls` sobre la carpeta, sin mostrar contenido); `umask` de WSL en `/mnt/c` no reemplaza la protección NTFS. No adjunte los archivos a Postman, logs ni Git.

Para confirmar igualdad de parámetros sin revelar claves, desde `docs/operacion-local` en WSL:

```bash
python3 - <<'PY'
from pathlib import Path
def env(p): return dict(x.split('=',1) for x in Path(p).read_text().splitlines() if '=' in x and not x.startswith('#'))
a, g = env('.env.auth'), env('.env.gateway')
for k in ('JWT_ISSUER','JWT_AUDIENCE','JWT_PUBLIC_KEY_BASE64'):
    assert a[k] == g[k], k + ' difiere'
assert 'JWT_PRIVATE_KEY_BASE64' not in g
print('Configuración pública JWT consistente')
PY
```

## 4. Construir artefactos e imágenes

PowerShell, desde `ms-auth`:

```powershell
$env:JAVA_HOME='C:\Program Files\Java\jdk-21.0.10'
$env:Path="$env:JAVA_HOME\bin;$env:Path"
java -version
.\mvnw.cmd clean package
Get-Item target\ms-auth-0.0.1-SNAPSHOT.jar
```

En otra terminal desde `ms-gateway-em`:

```powershell
$env:JAVA_HOME='C:\Program Files\Java\jdk-25.0.5.0.3'
$env:Path="$env:JAVA_HOME\bin;$env:Path"
java -version
mvn.cmd clean package
Get-Item target\ms-gateway-0.0.1-SNAPSHOT.jar
```

Las pruebas PostgreSQL de `ms-auth` son opt-in; para ejecutar las 106 con PostgreSQL real utilice la regresión aislada documentada en [G4](../../front-embargos/docs/SECURITY_E2E_G4.md). No active `MSAUTH_PG_IT` con datos manuales o existentes. Desde `front-embargos`:

```powershell
npm.cmd ci
npm.cmd run build -- --progress=false
Get-Item dist\angular-login\browser\index.html
```

El Dockerfile de Angular vuelve a construir la SPA en Node 20 Alpine y copia a Nginx Alpine. Para construir imágenes desde WSL sin enviar `.env`, `.secrets`, artefactos IDE ni `node_modules` al contexto Docker, el siguiente script copia solamente los JAR, Dockerfiles y fuentes Angular versionados de HEAD al directorio de compilación ignorado `.local-backup/operacion-local-build`:

```bash
cd /mnt/c/proyectos/gitproyectos/surtiensambles
bash docs/operacion-local/preparar-contextos.sh
docker build -t surtiensambles/ms-auth:local .local-backup/operacion-local-build/ms-auth
docker build -t surtiensambles/ms-gateway:local .local-backup/operacion-local-build/ms-gateway
docker build -t surtiensambles/angular:local .local-backup/operacion-local-build/angular
```

El contexto Angular toma la versión comprometida en HEAD; para probar cambios sin commit use `npm start` en Windows. El Dockerfile de `ms-auth` y el de Angular no excluyen suficientemente los secretos locales; evite construir con el directorio completo de esos componentes como contexto. `docker pull postgres:17` y `docker pull axllent/mailpit:v1.27` obtienen las imágenes ya utilizadas en G4.

## 5. Arranque individual mediante Docker

Desde Bash WSL, en `docs/operacion-local`, verifique que los recursos nuevos no existen (`docker network ls`, `docker volume ls`, `docker ps -a`) y cree una vez:

```bash
docker network create surti-local-net
docker volume create surti-local-pgdata
```

Si existen de una ejecución previa propia, reutilícelos mediante `docker network inspect surti-local-net` y `docker volume inspect surti-local-pgdata`. La modalidad Compose y la modalidad `docker run` comparten estos recursos; elija una modalidad para los contenedores. Use `docker start` para reiniciar contenedores ya creados. Los siguientes comandos crean contenedores nuevos:

```bash
docker run -d --name surti-local-postgres --network surti-local-net --network-alias postgres \
  --env-file .env.postgres -p 127.0.0.1:55433:5432 \
  -v surti-local-pgdata:/var/lib/postgresql/data \
  --health-cmd='pg_isready -U surti_local -d surtiensambles_local' \
  --health-interval=5s --health-timeout=3s --health-retries=20 postgres:17
docker exec surti-local-postgres pg_isready -U surti_local -d surtiensambles_local

docker run -d --name surti-local-mailpit --network surti-local-net --network-alias mailpit \
  -p 127.0.0.1:18026:8025 -p 127.0.0.1:11025:1025 axllent/mailpit:v1.27

docker run -d --name surti-local-auth --network surti-local-net --network-alias ms-auth \
  --env-file .env.auth -e SPRING_PROFILES_ACTIVE=docker surtiensambles/ms-auth:local

docker run -d --name surti-local-gateway --network surti-local-net \
  --env-file .env.gateway -e SPRING_PROFILES_ACTIVE=docker \
  -p 127.0.0.1:8080:8080 surtiensambles/ms-gateway:local

# Elegir esta variante o npm start, nunca ambas en 4200.
docker run -d --name surti-local-angular --network surti-local-net \
  -p 127.0.0.1:4200:80 surtiensambles/angular:local
```

Espere a que PostgreSQL indique `accepting connections` antes de arrancar autenticación. Verifique Gateway después del arranque de los dos JAR; el health de Gateway acredita únicamente su propio proceso. Un login con cuerpo vacío debe devolver 400, demostrando que la solicitud llega a `ms-auth`.

| Contenedor | Dependencias/red/puertos | Volumen y comprobación |
| --- | --- | --- |
| surti-local-postgres | surti-local-net; 55433 TCP loopback → 5432 | surti-local-pgdata; `docker exec surti-local-postgres pg_isready -U surti_local -d surtiensambles_local` |
| surti-local-mailpit | surti-local-net; 18026 web, 11025 SMTP loopback | sin volumen persistente; `curl -fsS http://localhost:18026/api/v1/messages -o /dev/null` |
| surti-local-auth | postgres, mailpit; 8081 interno | sin volumen de datos; login inválido vía Gateway y Flyway en logs |
| surti-local-gateway | ms-auth; 8080 loopback | sin volumen; `curl -fsS http://localhost:8080/actuator/health` |
| surti-local-angular | navegador usa Gateway; 4200 loopback → 80 | archivos estáticos dentro de imagen; `curl -fsS http://localhost:4200/ -o /dev/null` |

Para cada nombre anterior utilice `docker logs --tail 100 <nombre>`, `docker stop <nombre>`, `docker start <nombre>` o `docker restart <nombre>`. Las variables se aplican al crear contenedor, por lo que cambiar un `.env` requiere recreación del contenedor de aplicación identificado. La modalidad Compose simplifica esa operación. Detención ordenada de los componentes manuales creados: `docker stop surti-local-angular surti-local-gateway surti-local-auth surti-local-mailpit surti-local-postgres` (omita Angular si usa npm). Cada inspección debe limitarse a los campos de interés para evitar mostrar `Config.Env`.

## 6. Arranque con Compose

Archivos existentes:

- [`ms-auth/docker-compose.yml`](../../ms-auth/docker-compose.yml) fija `postgres_auth` y `ms-auth-container`, publica 5432 y 8081 y espera una imagen `ms-auth:1.0`. Úselo únicamente para su instalación existente; no lo emplee para este laboratorio. Carece de Mailpit.
- [`ms-gateway-em/compose.yaml`](../../ms-gateway-em/compose.yaml) construye Gateway y espera una red externa `GATEWAY_AUTH_NETWORK` (predeterminada `ms-auth_default`).
- [`front-embargos/compose.yaml`](../../front-embargos/compose.yaml) construye Angular/Nginx en 4200 y depende de red externa heredada `em-net`.
- [`front-embargos/e2e/compose.yaml`](../../front-embargos/e2e/compose.yaml) usa la base G4, 25 s de acceso y 12 s de OTP. Los scripts G4 crean otras cuentas; consulte su [manual de pruebas](../../front-embargos/docs/SECURITY_E2E_G4.md).

El nuevo [`compose.yaml`](compose.yaml) en este directorio es una alternativa documental de desarrollo persistente con nombres únicos y red y volumen externos previamente creados. Utiliza los contextos de build preparados; etiqueta las mismas imágenes que `docker run`. Los perfiles `full` (Java) y `web` (Nginx) permiten seleccionar componentes. Desde WSL, en `docs/operacion-local` y después de preparar archivos y recursos:

```bash
docker compose --profile full --profile web config --quiet
docker compose --profile full --profile web build
# Arranque con Angular/Nginx
docker compose --profile full --profile web up -d --wait --wait-timeout 120
# O Java + PostgreSQL + Mailpit; Angular desde npm start
docker compose --profile full up -d --wait --wait-timeout 120
docker compose --profile full --profile web ps -a
docker compose --profile full logs --tail 100 ms-auth gateway
docker compose --profile full restart gateway
docker compose --profile full up -d --no-deps --force-recreate ms-auth
docker compose --profile full --profile web stop
```

`up -d postgres mailpit` inicia solo datos y correo para desarrollo híbrido. `up -d ms-auth` y `up -d gateway` inician servicios individuales y dependencias declaradas. Para activar MFA cambie solamente `MFA_ENABLED=true` en `.env.auth` del laboratorio y ejecute la recreación de `ms-auth` indicada. MFA es global para todos los logins de ese proceso. Restaure `false` al finalizar si desea login directo. En la modalidad manual `docker run`, recree únicamente el contenedor de autenticación local con los mismos parámetros y el `.env.auth` actualizado, conservando el volumen de PostgreSQL. `restart` conserva el ambiente original del contenedor.

`stop` conserva contenedores, volumen y correo capturado durante la vida del contenedor. Mailpit no tiene volumen en este manual; volver a crearlo puede perder correos de prueba. Para concurrencia de WSL, si Docker se suspende al quedar inactivo mantenga temporalmente una terminal `wsl.exe -d Ubuntu -- sleep 3600` durante las pruebas y finalícela con Ctrl+C.

## 7. Desarrollo híbrido con IntelliJ IDEA

1. Detenga previamente los contenedores Java y Angular de este laboratorio. Desde WSL, en este directorio, ejecute `docker compose up -d postgres mailpit` y confirme los puertos 55433/11025.
2. Abra el repositorio o importe `ms-auth/pom.xml` y `ms-gateway-em/pom.xml` como módulos Maven. En *Project Structure > Modules > Dependencies* asigne JDK 21 a `ms-auth` y JDK 25 a `ms-gateway-em`. Maven Wrapper para el primero y Maven local para el segundo; configure JDK del importador/runner de Maven según módulo o terminal independiente.
3. *Run > Edit Configurations > Add Application* para `com.empresarial.MsAuthApplication`, módulo `ms-auth`, JRE 21, working directory `$PROJECT_DIR$/ms-auth`. Use perfil predeterminado (sin `SPRING_PROFILES_ACTIVE=docker`). Introduzca las variables de `.env.auth` en el diálogo de variables de entorno local, con `DB_HOST=localhost`, `DB_PORT=55433`, `MAIL_HOST=localhost`, `MAIL_PORT=11025`. Mantenga `MAIL_STARTTLS=false` y Mailpit como único destino. No versionar la Run Configuration con valores sensibles. Spring Boot no carga `.env` de forma automática; si IDEA permite cargar archivo env, use una copia local ignorada con las cuatro modificaciones; si no, configure las variables manualmente.
4. Cree otra configuración Application para `com.surtiensambles.gateway.MsGatewayApplication`, módulo `ms-gateway-em`, JRE 25, working directory `$PROJECT_DIR$/ms-gateway-em`. Use `JWT_PUBLIC_KEY_BASE64`, `JWT_ISSUER`, `JWT_AUDIENCE`, `GATEWAY_PORT=8080`, `GATEWAY_ALLOWED_ORIGINS` y timeouts de `.env.gateway`, pero `MS_AUTH_BASE_URL=http://localhost:8081`. Perfil predeterminado sin `docker`. No copie el archivo de auth al Gateway.
5. Inicie `ms-auth` primero (espere Flyway y Netty), después Gateway. Mantenga dos configuraciones activas simultáneamente en Run o Debug, cada una con su JDK. Puntos de interrupción útiles: `AuthController.login`, `LoginUseCase.authenticate`, `SessionService.refresh`, `JwtDecoderConfig.reactiveJwtDecoder` (arranque Gateway), `UserAuthorizationController.assign` y `RbacService.assignRole`. En WebFlux un breakpoint puede detener el hilo que procesa solicitudes; evite evaluaciones de tokens, claves, contraseñas y proxies que impriman el cuerpo.
6. Desde PowerShell en `front-embargos`, `npm.cmd start -- --host 127.0.0.1 --port 4200`. Abra el navegador en `http://localhost:4200`. Detenga los Run/Debug de IntelliJ y el servidor npm mediante sus controles habituales; finalmente `docker compose stop postgres mailpit`.

## 8. Verificación final

| Servicio | URL/dirección | Acceso esperado |
| --- | --- | --- |
| Angular | http://localhost:4200 | Host, portal y `/login`; SPA fallback |
| Gateway | http://localhost:8080/actuator/health | Host; 200 `{"status":"UP"}` |
| Login inválido | POST http://localhost:8080/api/auth/login cuerpo `{}` | Host; 400 desde ms-auth, confirma routing |
| Perfil | GET http://localhost:8080/api/users/me | Host; 401 sin Bearer y 200 con JWT válido |
| ms-auth directo | http://ms-auth:8081/actuator/health | Red Docker exclusivamente; autenticado, 200 si sus dependencias están saludables; en híbrido `localhost:8081` accesible desde host |
| Mailpit | http://localhost:18026 | Host loopback; mensajes de prueba |
| SMTP | mailpit:1025 / localhost:11025 | Red Docker / loopback híbrido |
| PostgreSQL | postgres:5432 / localhost:55433 | Red Docker / loopback autorizado; DB `surtiensambles_local` |

```powershell
curl.exe -sS http://localhost:8080/actuator/health
'{}' | curl.exe -sS -w "`n%{http_code}`n" -H 'Content-Type: application/json' --data-binary '@-' http://localhost:8080/api/auth/login
curl.exe -sS -o NUL -w '%{http_code}' http://localhost:8080/api/users/me
```

En PostgreSQL puede usar IntelliJ Database, pgAdmin o psql con el puerto local 55433, usuario y contraseña local, o `docker exec -it surti-local-postgres psql -U surti_local -d surtiensambles_local`. Compruebe `SELECT current_database(), current_user;` y `SELECT version, success FROM flyway_schema_history ORDER BY installed_rank;`. El health de autenticación directo requiere Bearer y no está publicado a través del Gateway; use el login 400 para verificar la cadena sin exponerlo. Continúe en [manual 02](02_ADMINISTRACION_USUARIOS_ROLES_PERMISOS.md).
