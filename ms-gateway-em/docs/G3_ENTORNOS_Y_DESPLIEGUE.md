# G3 — Entornos, CORS y despliegue del Gateway

## Configuración operativa

El Gateway mantiene el puerto 8080 en el contenedor y `ms-auth` utiliza 8081. El perfil local dirige las solicitudes a `http://localhost:8081`. El perfil Docker utiliza `http://ms-auth:8081`. Ambos comparten las rutas y la configuración de seguridad de `application.yml`.

| Variable | Valor o formato esperado |
| --- | --- |
| `JWT_PUBLIC_KEY_BASE64` | Clave pública RSA de `ms-auth`, DER X.509 en Base64, mínimo 2048 bits |
| `JWT_ISSUER` | Emisor configurado en `ms-auth` |
| `JWT_AUDIENCE` | Audiencia configurada en `ms-auth` |
| `MS_AUTH_BASE_URL` | URL HTTP(S) del servicio por entorno |
| `GATEWAY_PORT` | Puerto local o publicado por Compose, 8080 por defecto |
| `GATEWAY_ALLOWED_ORIGINS` | Orígenes explícitos separados por comas, `http://localhost:4200` por defecto |
| `GATEWAY_CONNECT_TIMEOUT_MS` | 2000 milisegundos por defecto |
| `GATEWAY_RESPONSE_TIMEOUT` | 10 segundos por defecto |
| `GATEWAY_AUTH_NETWORK` | Red Docker externa del proyecto de autenticación, `ms-auth_default` por defecto |

El archivo `.env.example` documenta valores de referencia. Configurar las variables en el entorno de ejecución o en un `.env` local ignorado por Git. La clave privada y las credenciales PostgreSQL pertenecen a `ms-auth`.

## Routing y seguridad

Las rutas activas apuntan a los controladores vigentes de `ms-auth` para autenticación, perfil y administración de roles, permisos y asignaciones de usuario. Se conserva la ruta original, el método y el Bearer. El Gateway elimina los headers de identidad aportados por el cliente. Los endpoints públicos conservan la allowlist de POST de G2. La autorización de negocio se aplica en `ms-auth`.

Los cambios de G3 retiraron las rutas heredadas del Gateway. La revisión de cierre G4 confirmó las siguientes rutas en la configuración anterior (algunas existían solamente en el perfil local):

| Ruta anterior | Prefijos retirados |
| --- | --- |
| reader | `/api/process-document-auto/**`, `/api/pawsl/**`, `/api/clasificacion/**`, `/api/train/**`, `/api/process-document-manual/**` |
| extractor | `/api/oficio-extractor/**` |
| process | `/api/process/**` |
| managers | `/api/catalogos/**`, `/api/parametros/**`, `/api/catalogosTipoCuenta/**`, `/api/catalogosTipoProceso/**` |
| orquestador | `/api/flowdocuments/**`, `/api/traindocumentsflow/**` |
| seguridad | `/v1/**` (incluido antiguo acceso público `/v1/auth/**`) |
| validation | `/api/verificacion/**` |
| notifications | `/api/notifications/**` |

La búsqueda ampliada de prefijos y constantes encontró referencias internas residuales en `front-embargos/src/app/features/services/{verificacion,process,lao,ca,manager}` y `src/environments/environment*.ts`. Estos servicios dependen de `environment.apiPrefix`, ausente en la configuración actual; el router de la aplicación base no ofrece sus módulos heredados. Se encontraron también controladores y configuración de seguridad de referencia en `ms-security-em`. Los consumidores que aún invoquen estos prefijos recibirán 401 sin autenticación o 404 con JWT válido. La migración de consumidores externos sigue sin verificarse y debe resolverse antes de desplegar en un entorno compartido.

La política CORS reside en `CorsConfig` y se aplica en Spring Security antes de la autenticación. Permite GET, POST, PUT, DELETE y OPTIONS; admite Authorization, Content-Type, Accept, Origin y X-Requested-With. Angular envía Bearer y refresh token según el contrato vigente, sin cookies de sesión, por lo que las credenciales CORS permanecen desactivadas. Los orígenes admitidos se configuran por entorno y se rechazan comodines.

Se exponen únicamente `GET /actuator/health` y su estado global para monitorización pública. El healthcheck de Compose verifica el estado HTTP del proceso Gateway. La disponibilidad de `ms-auth` se comprueba mediante una solicitud enrutada separada. El logging de solicitudes registra método, identificador de ruta, duración y estado. Se utiliza INFO y se evita registrar cuerpos, encabezados y rutas aportadas por el cliente en el filtro.

## Resiliencia

Los timeouts de conexión y respuesta son configurables. Una respuesta demasiado lenta produce HTTP 504. Se deshabilitan los reintentos automáticos del transporte, porque login, refresh, MFA y cambios administrativos pueden tener efectos persistentes. Una operación de refresh con respuesta perdida puede haber rotado la credencial; el frontend aplica su política de reautenticación para un resultado indeterminado. El circuito de resiliencia y los reintentos por ruta quedan sujetos a una política de operación futura y pruebas de carga.

## Ejecución

Desde Windows, seleccionar JDK 25 para el Gateway y ejecutar `mvn clean package` en `ms-gateway-em`. Para ejecución local, inyectar los valores JWT e iniciar `java -jar target/ms-gateway-0.0.1-SNAPSHOT.jar` con `ms-auth` disponible en el puerto 8081.

Para Docker, iniciar el proyecto `ms-auth` con su configuración habitual y comprobar el nombre de su red en WSL mediante `docker network ls`. Desde el directorio `ms-gateway-em`, configurar el `.env` con los valores públicos correspondientes y ejecutar:

```bash
docker compose config --quiet
docker compose up --build -d
docker compose ps
curl -fsS http://localhost:8080/actuator/health
```

El servicio de autenticación ya tiene una red Compose con alias `ms-auth`. Reutilizarla evita cambios de infraestructura en ese proyecto y elimina el puerto 8081 como destino host dentro del Gateway. Una red dedicada de borde requeriría cambiar también la configuración de `ms-auth`. En caso de rollback, reinstalar la imagen y la configuración de Gateway de la versión previamente validada, considerando que las configuraciones anteriores de rutas y JWT difieren.

## Validación reproducible

El test `GatewayHttpTest` usa el servidor Netty real del Gateway en puerto aleatorio y un destino HTTP controlado. Cubre health, CORS de varios orígenes, rechazo de origen desconocido, 401, preservación de 403, forwarding y saneamiento de headers, así como timeout. `JwtDecoderConfigTest` comprueba la firma y los claims con claves efímeras.

Para verificar la conectividad Docker con un `ms-auth` real y PostgreSQL descartable, empaquetar los dos servicios y ejecutar desde WSL:

```bash
bash ms-gateway-em/docs/g3-docker-smoke.sh
```

La prueba crea una red exclusiva y publica el Gateway en un puerto efímero. Genera claves RSA y credenciales PostgreSQL de prueba, utiliza una base nueva y elimina únicamente los contenedores, red y datos de ese laboratorio al finalizar. Requiere imágenes `postgres:17`, `eclipse-temurin:21-jre` y `eclipse-temurin:25-jre`, Docker Compose, OpenSSL y curl. No necesita cuentas existentes ni SMTP.

La certificación funcional completa de login, MFA, refresh, logout, RBAC real y frontend corresponde a G4.

## Resultados — 2026-12-18

| Validación | Resultado |
| --- | --- |
| `mvn clean package`, JDK 25.0.5.0.3 | BUILD SUCCESS, 19 pruebas, 0 fallos, 0 errores, 0 omitidas |
| `JwtDecoderConfigTest` | 9 casos, firma RS256, expiración inmediata, rechazo HS256 y claims inválidos |
| `ClaimsForwardingFilterTest` | 1 caso de neutralización de headers |
| `GatewayHttpTest` | 8 casos HTTP, incluidos CORS de varios orígenes y timeout 504 |
| `MsGatewayApplicationTests` | 1 caso de contexto Spring |
| Compose y build Docker | Imagen Java 25 construida y contenedor healthy |
| Laboratorio Docker con `ms-auth` real y PostgreSQL 17 | HTTP 400 al enviar login inválido, 401 de perfil sin JWT, health UP, preflight con el origen permitido |

La primera ejecución de las nuevas pruebas CORS utilizaba el cliente WebTestClient autoconfigurado y produjo 403 con orígenes permitidos. Se ajustó el procesamiento explícito de la lista de orígenes y se conectó el cliente al puerto Netty real. Las pruebas posteriores y el preflight en Docker pasaron. El perfil Docker se verificó con su configuración efectiva por Compose y resolución por alias `ms-auth` en la red del laboratorio. La base PostgreSQL que ya existía en el entorno de desarrollo se preservó.

La continuación G4 validó la arquitectura completa en Chrome con Angular, Gateway, `ms-auth`, PostgreSQL 17 y Mailpit. Consultar [operación y evidencia G4](../../front-embargos/docs/SECURITY_E2E_G4.md).
