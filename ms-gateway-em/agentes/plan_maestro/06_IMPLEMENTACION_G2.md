# Implementación G2 — Integración segura con ms-auth

**Estado:** COMPLETADA

**Fecha:** 2026-11-27

**Alcance:** validación JWT RS256, ruta local de autenticación, reglas de acceso y neutralización de headers falsificables. No se modificó `ms-auth`, Docker Compose, Dockerfile, CORS ni rutas heredadas.

## Verificación G2.0

### Hechos comprobados

- `ms-auth` escucha en el puerto `8081` tanto en su perfil principal como en el perfil Docker. Durante esta fase el puerto local no estaba disponible.
- `ms-auth` firma access tokens con `RS256`. Su clave pública se carga como Base64 de DER X.509 mediante `JWT_PUBLIC_KEY_BASE64`; la clave privada se carga separadamente en `ms-auth` y no se usa ni se declara en el Gateway.
- Los claims emitidos y comprobados por `ms-auth` son `iss`, `aud`, `sub` numérico positivo, `iat`, `exp`, `jti` y `permissions`. `permissions` es una colección de códigos; no es un claim `roles` ni `authorities`.
- Las rutas públicas reales de `ms-auth` son únicamente los `POST` de registro, login, refresh, recuperación/reset de contraseña, verificación de email y MFA. Logout, sesiones, perfil, cambio de contraseña y `/api/users/me` requieren JWT.
- `ms-auth` tenía 190 modificaciones locales preexistentes al inspeccionarlo. No se modificó ni se revirtió ningún archivo suyo.
- El Gateway mantiene `java.version` 25; el entorno disponible no admite ese release.

### Compatibilidad

No se encontró una incompatibilidad contractual que requiera modificar `ms-auth`. La clave pública, emisor y audiencia que usa el Gateway emplean exactamente los nombres de variables y el formato de carga verificados en `ms-auth`.

## Cambios aplicados

| Archivo | Cambio | Motivo |
|---|---|---|
| `src/main/java/com/surtiensambles/gateway/config/JwtDecoderConfig.java` | Sustituido decoder HMAC por decoder RSA con `SignatureAlgorithm.RS256`; valida firma, expiración, emisor, audiencia, `sub`, `jti` y estructura de `permissions`. | Alinear la validación con el contrato real de `ms-auth` y rechazar HS256. |
| `src/main/java/com/surtiensambles/gateway/config/SecurityConfig.java` | Allowlist explícita de endpoints públicos reales, restringida a `POST`. | Evitar publicar toda la familia `/api/auth/**`. |
| `src/main/java/com/surtiensambles/gateway/filters/ClaimsForwardingFilter.java` | Elimina en toda solicitud `X-User-Id`, `X-Authorities` y `X-Permissions`; ya no infiere roles ni authorities. | Los headers del cliente son falsificables y `permissions` no equivale a roles. |
| `../../src/main/resources/application.yml` | Ruta `ms-auth` para `/api/auth/**` y `/api/users/me` con `MS_AUTH_BASE_URL`; retirada la configuración HMAC heredada. | Conservar path, método, body y headers estándar sin claves simétricas en configuración. |
| `src/main/resources/application-docker.yml` | Retirada la configuración HMAC heredada, sin añadir ruta o red de `ms-auth`. | Eliminar configuración de secreto obsoleta; conectividad Docker se reserva para G3. |
| `src/test/java/com/surtiensambles/gateway/config/JwtDecoderConfigTest.java` | Pruebas unitarias preparadas para RS256 válido, expirado, firma de otra clave y HS256. | Cubrir los rechazos criptográficos esenciales cuando haya JDK 25. |
| `src/test/java/com/surtiensambles/gateway/filters/ClaimsForwardingFilterTest.java` | Prueba que verifica el retiro de headers falsificados en una solicitud a login, que es pública. | Confirmar que el saneamiento no depende de autenticación previa. |
| `src/test/java/com/surtiensambles/gateway/MsGatewayApplicationTests.java` | Genera una clave pública efímera para cargar el contexto. | Mantener la prueba de contexto compatible con la nueva configuración sin almacenar claves. |
| `agentes/plan_maestro/04_PLAN_ADAPTACION_GATEWAY.md` | Registrado el resultado de G2. | Mantener el plan maestro consistente. |

## Configuración requerida

| Variable | Formato y uso |
|---|---|
| `JWT_PUBLIC_KEY_BASE64` | Clave pública RSA Base64 de DER X.509, emitida/configurada por `ms-auth`. No es una clave privada. |
| `JWT_ISSUER` | Emisor exacto configurado en `ms-auth`. |
| `JWT_AUDIENCE` | Audiencia exacta configurada en `ms-auth`. |
| `MS_AUTH_BASE_URL` | URL base no secreta del servicio `ms-auth`; para local se usa `http://localhost:8081` si no se define. La URL de Docker se definirá en G3. |

No se incluyeron claves privadas, claves públicas concretas, tokens, contraseñas ni secretos en el repositorio.

## Routing comprobado

| Ruta Gateway | Destino local | Transformación |
|---|---|---|
| `/api/auth/**` | `MS_AUTH_BASE_URL` | Ninguna. El path original, método HTTP, JSON y headers estándar se conservan. |
| `/api/users/me` | `MS_AUTH_BASE_URL` | Ninguna. Soporta los métodos reales GET, PUT y DELETE del servicio. |

El Gateway no define filtros de reescritura ni de body para estas rutas; por ello las respuestas y errores del downstream se proxifican sin cambio funcional introducido por G2. No hay timeout específico del Gateway configurado todavía; su valor y la política de fallos quedan pendientes de G3.

## Matriz de acceso

| Método y ruta | Gateway | Contrato ms-auth |
|---|---|---|
| `POST /api/auth/register` | Pública | Pública |
| `POST /api/auth/login` | Pública | Pública |
| `POST /api/auth/refresh` | Pública | Pública |
| `POST /api/auth/password/recovery`, `/password/reset` | Públicas | Públicas |
| `POST /api/auth/email/verification`, `/email/verification/confirm` | Públicas | Públicas |
| `POST /api/auth/mfa/verify`, `/mfa/resend` | Públicas | Públicas |
| `POST /api/auth/logout`, `/logout-all` | Protegidas | Protegidas |
| `GET /api/auth/sessions`, `DELETE /api/auth/sessions/{sessionId}` | Protegidas | Protegidas |
| `GET /api/auth/profile`, `POST /api/auth/password/change` | Protegidas | Protegidas |
| `GET`, `PUT`, `DELETE /api/users/me` | Protegidas | Protegidas |
| Otros `/api/auth/**` | Protegidos | No se convierten en públicos por el Gateway |

`/v1/auth/**` permanece público por compatibilidad legacy y no constituye una ruta de `ms-auth`; su retiro requiere confirmar consumidores.

## Claims e identidad

- El Gateway acepta `permissions` únicamente como una colección de strings no vacíos en un JWT cuya firma y claims estándar ya fueron validados.
- No busca ni genera `roles` o `authorities`, ni transforma permisos a roles.
- Se eliminan siempre `X-User-Id`, `X-Authorities` y `X-Permissions`, incluso en rutas públicas, antes de enviar la solicitud downstream.
- No se propagan headers de identidad propios en G2 porque ningún contrato downstream los exige. El bearer token se conserva y `ms-auth` valida por su propio mecanismo el token de las operaciones protegidas.

## Pruebas y evidencia

| Prueba | Estado | Resultado / motivo |
|---|---|---|
| Unitarias: RS256 válido, expirado, firma inválida y HS256 | Preparadas | `JwtDecoderConfigTest` genera claves y tokens efímeros; no se ejecutó por el bloqueo de JDK. |
| Header spoofing en ruta pública | Preparada | `ClaimsForwardingFilterTest` verifica que se remueven los tres headers de identidad antes del downstream; no se ejecutó por el bloqueo de JDK. |
| `mvn -q test` | Ejecutada | Bloqueada antes de compilar: `release version 25 not supported`. El entorno tiene JDK 21; no se cambió el release del proyecto. |
| Login, MFA, refresh, logout y perfil por Gateway | No ejecutadas | `ms-auth` no estaba escuchando en `localhost:8081`; requieren instancia y datos de desarrollo autorizados. |
| Rutas públicas/protegidas, headers falsificados y propagación | No ejecutadas end-to-end | Requieren JDK 25 e instancia autorizada de `ms-auth`. La neutralización se verificó por inspección del filtro. |

## Riesgos y pendientes para G3/G4

1. El perfil Docker aún no tiene ruta ni DNS/red para `ms-auth`; agregarlo sin confirmar su topología está fuera de G2.
2. La ruta legacy `reader` continúa usando localmente el puerto 8081 y puede competir conceptualmente con `ms-auth`; no se eliminó por falta de consumidores confirmados.
3. CORS permanece duplicado entre YAML y código, y el perfil Docker conserva una política permisiva de headers. Su consolidación pertenece a G3.
4. `/v1/auth/**` y las rutas de Embargos permanecen por compatibilidad, con consumidores sin identificar.
5. No hay configuración específica de timeouts para `ms-auth`; debe definirse por entorno junto con circuit breaking y observabilidad en G3.
6. Para ejecutar build y pruebas se requiere instalar/seleccionar JDK 25. No se debe rebajar la versión Java para ocultar el bloqueo.

## Criterios de salida G2

- [x] Decoder RS256 sin fallback HMAC ni clave privada en Gateway.
- [x] Emisor, audiencia y clave pública cargados externamente con el formato de `ms-auth`.
- [x] Ruta local hacia los endpoints comprobados de `ms-auth`, sin inventar endpoints ni reescribir paths.
- [x] Reglas públicas/protegidas explícitas según contrato real.
- [x] Headers de identidad del cliente neutralizados en todas las rutas.
- [x] Pruebas unitarias preparadas y bloqueo de ejecución documentado.
- [ ] Pruebas de integración y despliegue Docker, pendientes de G3/G4 y de JDK 25.
