# Fase 2A — Validación de integración Frontend, Gateway y ms-auth

**Fecha:** 2026-12-01  
**Estado:** diagnóstico estático completado; integración en ejecución no verificada.  
**Alcance:** Angular → `ms-gateway-em` → `ms-auth`. No se modificó código, configuración, dependencias ni datos.

## 1. Evidencia, alcance y terminología

| Tipo | Significado en este documento |
| --- | --- |
| **INSPECCIÓN** | Confirmado leyendo archivos del árbol local. |
| **EJECUCIÓN** | Confirmado contra servicios levantados. |
| **PENDIENTE** | No pudo verificarse; no se infiere como funcional. |

Documentos previos equivalentes inspeccionados: `01_DIAGNOSTICO_FRONTEND.md`, `02_DIAGNOSTICO_MS_AUTH.md`, `03_MATRIZ_CONTRATOS_AUTH.md`, `04_RIESGOS_Y_BLOQUEOS.md` y `05_ARQUITECTURA_FRONTEND_SURTIENSAMBLES.md`. Los nombres difieren de los citados inicialmente en la solicitud, pero cubren el mismo propósito. No se reemplaza ninguno.

## 2. Arquitectura observada

```mermaid
flowchart LR
  A[Angular :4200] -->|HTTP, CORS| G[ms-gateway-em :8080]
  G -->|/api/auth/**\n/api/users/me| AU[ms-auth :8081]
  G -->|JWT RS256\nissuer, audience, sub, jti, permissions| G
  AU -->|emite JWT RS256\nrefresh rotatorio| A
```

La arquitectura objetivo Angular → Gateway → `ms-auth` coincide con la configuración local de Gateway, pero no ha sido demostrada con procesos activos. Angular todavía contiene rutas y contratos heredados (`/v1/auth/*`), por lo cual su implementación actual no consume el contrato observado.

## 3. Rutas, puertos y perfiles reales

| Componente | Archivo inspeccionado | Configuración observada | Estado |
| --- | --- | --- | --- |
| Frontend | `front-embargos/src/environments/environment*.ts` | `http://localhost:8080`, pero con `/v1/auth` heredado | INSPECCIÓN: incompatible con el contrato nuevo. |
| Gateway local | `ms-gateway-em/src/main/resources/application.yml` | `server.port: 8080`; ruta `ms-auth` para `/api/auth/**,/api/users/me`; destino `${MS_AUTH_BASE_URL:http://localhost:8081}` | INSPECCIÓN: ruta declarada. |
| Gateway Docker | `ms-gateway-em/src/main/resources/application-docker.yml` | Puerto `8080`; no declara ruta `ms-auth` | INSPECCIÓN: no apto aún para la integración. |
| Gateway Compose | `ms-gateway-em/compose.yaml` | Publica `8080:8080` | INSPECCIÓN. |
| ms-auth | `ms-auth/src/main/resources/application.yaml` | `server.port: 8081` | INSPECCIÓN. |
| Perfil local explícito | recursos de Gateway y `ms-auth` | No se observó `application-local.yml`/`.yaml` | INSPECCIÓN: se aplica configuración base y variables de entorno. |

### 3.1 Hallazgo crítico: colisión potencial en 8081

En la configuración local del Gateway, la ruta heredada `reader` también apunta a `http://localhost:8081`, mientras `ms-auth` usa el mismo puerto por defecto. Dos procesos distintos no pueden escuchar simultáneamente en el mismo puerto y host. Además, ambos prefijos serían encaminados al proceso que ocupe ese puerto. La ruta `reader` está fuera del alcance del frontend nuevo, pero la colisión debe resolverse por el propietario del Gateway antes de levantar ambos servicios locales.

### 3.2 Hallazgo crítico: perfil Docker incompleto

El perfil Docker mantiene rutas de servicios heredados y un comentario que difiere la ruta de `ms-auth`; no se encontró un destino Docker para `/api/auth/**` ni `/api/users/me`. La ruta local no debe interpretarse como evidencia de que el contenedor enrute autenticación.

## 4. Gateway: seguridad, CORS y JWT

### 4.1 Rutas públicas y protegidas

`ms-gateway-em/src/main/java/com/surtiensambles/gateway/config/SecurityConfig.java` permite `OPTIONS` y, por `POST`, los siguientes endpoints: registro, login, refresh, recuperación/restablecimiento de contraseña, verificación de correo y MFA. El resto de `/api/**` exige JWT. Por inspección, login, registro, MFA y refresh pueden atravesar el filtro sin Bearer previo; logout, perfil y sesiones requieren Bearer.

### 4.2 CORS

Hay dos fuentes de configuración: `application.yml` define Global CORS y `config/CorsConfig.java` registra `CorsWebFilter`/`CorsConfigurationSource`; la segunda permite `http://localhost:4200`, métodos incluidos `PATCH`, cabeceras `Authorization` y `Content-Type`, y credenciales. El filtro por defecto deduplica cabeceras CORS. Esto parece compatible con Angular local, pero dos capas CORS aumentan el riesgo de divergencia y debe validarse en ejecución, sin retirar ninguna en esta fase.

### 4.3 Validación de JWT

`JwtDecoderConfig` del Gateway exige RSA de al menos 2048 bits, algoritmo RS256, issuer, audience, tiempos estándar, `sub` numérico positivo, `jti` no vacío y `permissions` como colección de cadenas no vacías. `ClaimsForwardingFilter` elimina cabeceras de identidad falsificables antes de enviar downstream; no convierte claims en cabeceras.

`ms-auth` emite RS256 con `iss`, `aud`, `sub` numérico, `iat`, `exp`, `jti` y `permissions` normalizados. Por estructura, los claims exigidos son compatibles. **PENDIENTE:** comparar en ejecución que las variables no sensibles `JWT_ISSUER`, `JWT_AUDIENCE` y la clave pública del Gateway correspondan con la clave pública/issuer/audience de `ms-auth`; sus valores no se leyeron ni se documentan.

## 5. Matriz de endpoints de autenticación

Todos los endpoints siguientes existen por inspección de `AuthController`; `GET /api/users/me` existe en `UsuarioController`.

| Endpoint | Gateway local | Público en Gateway | Contrato observado | Evidencia |
| --- | --- | --- | --- | --- |
| `POST /api/auth/email/verification` | Sí, `/api/auth/**` | Sí | Solicitud de verificación; `202` | INSPECCIÓN |
| `POST /api/auth/email/verification/confirm` | Sí | Sí | Confirma token; respuesta `{ verified }` | INSPECCIÓN |
| `POST /api/auth/register` | Sí | Sí | `UsuarioRequest`; `201` | INSPECCIÓN |
| `POST /api/auth/login` | Sí | Sí | `LoginRequest(username,password)` → `AuthResponse` o desafío MFA | INSPECCIÓN |
| `POST /api/auth/mfa/verify` | Sí | Sí | `{challengeId,code}` → tokens | INSPECCIÓN |
| `POST /api/auth/mfa/resend` | Sí | Sí | `{challengeId}`; `202` | INSPECCIÓN |
| `POST /api/auth/refresh` | Sí | Sí | `{refreshToken}` → par rotado | INSPECCIÓN |
| `POST /api/auth/logout` | Sí | No | Bearer + `{refreshToken}`; `204` | INSPECCIÓN |
| `POST /api/auth/logout-all` | Sí | No | Bearer; `204` | INSPECCIÓN |
| `GET /api/auth/sessions` | Sí | No | Bearer → sesiones del sujeto | INSPECCIÓN |
| `DELETE /api/auth/sessions/{sessionId}` | Sí | No | Bearer; `204` | INSPECCIÓN |
| `GET /api/auth/profile` | Sí | No | Bearer → `UsuarioResponse` | INSPECCIÓN |
| `GET /api/users/me` | Sí, explícito | No | Bearer → `UsuarioResponse` | INSPECCIÓN |

`/api/auth/profile` y `/api/users/me` coexisten y ambos están implementados. Para el frontend nuevo se mantiene la decisión previa de usar `/api/users/me` para perfil. Las rutas administrativas de `ms-auth` (`/api/roles`, `/api/permissions`, `/api/users/{userId}`) no coinciden con la ruta actual de Gateway y por tanto no deben consumirse sin una decisión explícita de Gateway.

### 5.1 Contratos clave

- `LoginRequest`: `username` obligatorio, máximo 100; `password` obligatorio.
- `AuthResponse`: `token`, `tokenType`, `expiresAt`, `expiresInSeconds`, `refreshToken`, `refreshExpiresAt`, `sessionId`, `challengeId`, `mfaRequired`.
- Cuando MFA es obligatorio, el flujo de autenticación devuelve desafío y no debe tratarse como sesión autenticada; la emisión de tokens ocurre después de `mfa/verify`.
- `RefreshRequest`: `refreshToken` obligatorio, máximo 512. El backend consume el token previo y rota el par; detectar reutilización revoca la familia de refresh tokens.
- Access token: límite configurado en código entre 1 y 900 segundos. TTL efectivo, TTL absoluto de sesión y TTL de refresh provienen de variables de entorno y no se verificaron por ejecución.
- `permissions` del JWT se transforma en authorities en `ms-auth`; el Gateway valida su forma, no aplica una política de permiso por endpoint en el código inspeccionado.

## 6. Cookies, sesiones y CORS

No se encontraron `ResponseCookie`, `Set-Cookie`, `HttpOnly`, `SameSite` ni adición de cookies en el código fuente de `ms-auth`. El refresh token se devuelve en `AuthResponse` y se recibe en el cuerpo de refresh/logout. Por tanto, el contrato actual no implementa cookie HttpOnly; dicha alternativa requeriría cambios coordinados en `ms-auth`, Gateway y frontend.

El backend de `ms-auth` no necesita exponer CORS al navegador si sólo recibe solicitudes a través del Gateway. La política que importa para el navegador es la del Gateway o una futura topología de mismo origen.

## 7. Pruebas de integración

| Prueba | Resultado | Evidencia / razón |
| --- | --- | --- |
| TCP Gateway `localhost:8080` | No disponible | `Test-NetConnection` devolvió `False`. |
| TCP ms-auth `localhost:8081` | No disponible | `Test-NetConnection` devolvió `False`. |
| `OPTIONS` Gateway desde `http://localhost:4200` | No verificada | No hubo listener en `8080`. |
| Health Gateway | No verificada | Sin listener. |
| Login, MFA, refresh y logout por Gateway | No ejecutados | Servicios no levantados; no se suministraron credenciales locales autorizadas. |
| Acceso Bearer válido/inválido | No ejecutado | No se emiten ni exponen tokens durante diagnóstico. |
| Seguridad y contratos | Verificación estática | Controladores, `SecurityConfig`, JWT y pruebas `WebTestClient` inspeccionados; pruebas no ejecutadas. |

No se ejecutaron pruebas de Maven o Angular: esta fase prohíbe instalar dependencias y no requiere generar artefactos. Las pruebas unitarias existentes son evidencia de intención de contrato, no evidencia de un entorno integrado operativo.

## 8. Riesgos y recomendaciones

1. Resolver la colisión potencial de `reader` y `ms-auth` en `localhost:8081` y documentar puertos propietarios.
2. Completar el perfil Docker del Gateway con la ruta de autenticación y su destino de red, sin copiar valores secretos en repositorio.
3. Levantar Gateway y `ms-auth` con configuración local autorizada; verificar `OPTIONS`, login de cuenta de prueba, perfil, refresh, logout y rechazo 401/403 sin registrar tokens.
4. Comparar mediante configuración segura issuer, audience y clave pública entre ambos servicios antes de aceptar tokens en integración.
5. Mantener el frontend limitado al Gateway y retirar progresivamente su contrato `/v1/auth/*` sólo en una fase de implementación autorizada.

## 9. Dependencias para cerrar la validación

- Instancia local de Gateway y `ms-auth` arrancada sin colisión de puertos.
- Variables JWT compatibles configuradas fuera de la documentación.
- Base de datos y configuración de correo/MFA acordes al entorno local.
- Cuenta de prueba autorizada y un procedimiento de prueba que no active bloqueos por intentos fallidos.
- Decisión de sesión de [09_POLITICA_SESION_FRONTEND.md](09_POLITICA_SESION_FRONTEND.md).

## 10. Cierre Fase 2A.3 — Validación posterior a las decisiones aprobadas

### 10.1 Correcciones comprobadas y hallazgos que permanecen

| Hallazgo de Fase 2A | Estado al 2026-12-01 | Evidencia |
| --- | --- | --- |
| Ruta local Gateway → `ms-auth` | **Comprobada parcialmente** | Las solicitudes inválidas `POST /api/auth/login` y `POST /api/auth/refresh` por `http://localhost:8080` reciben `400`, igual que `ms-auth` directo. No prueba login real ni emisión de token. |
| CORS desde Angular local | **Comprobada parcialmente** | `OPTIONS /api/auth/login` en Gateway devuelve `200`, `Access-Control-Allow-Origin: http://localhost:4200`, métodos permitidos y credenciales. |
| Rutas protegidas | **Comprobada parcialmente** | `GET /api/users/me` sin Bearer devuelve `401` por Gateway y directo. `POST /api/auth/logout` sin Bearer devuelve `401`. |
| Puerto/destino local `8081` | **Riesgo pendiente** | La configuración continúa enviando `reader` y `ms-auth` a `localhost:8081`. Las llamadas HTTP a `8081` respondieron, pero la inspección del sistema operativo no enumeró listeners; esto puede ocurrir con reenvío de puertos/entorno virtualizado. No identifica al proceso dueño ni elimina la colisión de configuración. |
| Ruta Docker de `ms-auth` | **Pendiente** | `application-docker.yml` sigue sin ruta `/api/auth/**,/api/users/me` ni destino de `ms-auth`. |
| Contrato Angular heredado | **Pendiente de Fase 3** | El frontend continúa con `/v1/auth/*`, `jwt/status`, refresh por cookie y persistencia local; no coincide con `ms-auth`. |

### 10.2 Pruebas ejecutadas en esta etapa

| Prueba | Resultado | Alcance |
| --- | --- | --- |
| `OPTIONS http://localhost:8080/actuator/health` | `200` con CORS para `http://localhost:4200` | Gateway/CORS, no health funcional. |
| `OPTIONS http://localhost:8080/api/auth/login` | `200` con CORS para `http://localhost:4200` | Preflight de login por Gateway. |
| `POST /api/auth/login` con `{}` vía Gateway y directo | `400` | Endpoint público y validación alcanzables; no se enviaron credenciales. |
| `POST /api/auth/refresh` con `{}` vía Gateway | `400` | Endpoint público y validación alcanzables; no se usó refresh token. |
| `GET /api/users/me` sin Bearer vía Gateway y directo | `401` | Protección Bearer observable. |
| `POST /api/auth/logout` sin Bearer vía Gateway | `401` | Protección Bearer observable. |
| Login válido, MFA, perfil autenticado, refresh válido y logout válido | No ejecutada | No se proporcionaron credenciales autorizadas ni se generaron tokens durante la fase. |

El intento de enumerar puertos mediante `Get-NetTCPConnection` no listó listeners, aunque las solicitudes HTTP obtuvieron respuestas. Se conserva la evidencia HTTP como prueba de disponibilidad de ruta, y se deja pendiente identificar el proceso/host propietario de `8081` mediante el entorno de ejecución autorizado.

### 10.3 Matriz final de decisiones de integración

| Tema | Decisión aprobada | Estado técnico | Acción futura |
| --- | --- | --- | --- |
| Arquitectura | Angular → Gateway → `ms-auth` | Ruta local parcialmente validada | Prueba con sesión autorizada. |
| Sesión | Tokens sólo en memoria | Compatible conceptualmente; frontend actual no lo aplica | Implementar en Fase 3. |
| Recarga | Reautenticación | Aprobada | Implementar en Fase 3. |
| Cierre de sesión | Conservar outbox por usuario | Diseño aprobado | Implementación offline futura. |
| Offline | Nivel 2 | Diseño documentado | Contratos por microservicio futuro. |
| Puertos | Resolver si aplica | Riesgo de ruta duplicada a `8081` sigue abierto | Propietario Gateway/infraestructura. |
| Docker | Ruta `ms-auth` | No configurada en perfil Docker | Propietario Gateway/infraestructura. |
| Contrato Angular | Migrar de `/v1/auth/*` a `/api/auth/*` | Incompatibilidad confirmada | Fase 3. |
