# Plan de adaptación del API Gateway

**Estado:** G1 y G2 implementadas el 2026-11-27; G3 y G4 implementadas y validadas el 2026-12-18.

## Arquitectura objetivo

```text
Angular Surtiensambles → Gateway Surtiensambles → ms-auth (RS256)
```

El Gateway enruta y aplica controles de borde; no contiene negocio, credenciales ni autorización propia de los microservicios.

## G1 — Desacoplamiento Embargos

| Campo | Definición |
|---|---|
| Objetivo | Inventariar y separar paquetes, nombres, rutas, artefactos y configuración Embargos sin eliminar rutas sin conocer consumidores. |
| Dependencias | Consumidores legacy identificados y decisión de compatibilidad/migración. |
| Archivos previsibles | Clase principal, paquetes, banner, POM, YAML, Docker/Compose; lista definitiva antes de editar. |
| Pruebas | Contexto y no regresión de rutas que se acuerde conservar. |
| Aceptación | Ningún acoplamiento Embargos activo queda sin propietario, consumidor y plan de migración. |
| Riesgo / rollback | Romper consumidores desconocidos; usar compatibilidad temporal o versión previa autorizada. |

**Resultado G1:** completado sin eliminar rutas ni modificar seguridad. La identidad interna pasó a `com.surtiensambles.gateway`, `ms-gateway` y `API Gateway de Surtiensambles`. Las rutas, filtros y configuración de seguridad heredados se conservan sin cambios funcionales hasta G2/G3; su clasificación y los archivos afectados se registran en `05_IMPLEMENTACION_G1.md`.

## G2 — Integración segura con `ms-auth`

| Campo | Definición |
|---|---|
| Objetivo | Routing explícito, JWT RS256 con clave pública externa y reglas de acceso según contrato real. |
| Dependencias | URL/nombre por entorno, clave pública, issuer, audience y contrato downstream de propagación. |
| Archivos previsibles | Decoder, seguridad, filtros y rutas/configuración por entorno; se confirmarán antes de cambio. |
| Decisiones | Allowlist pública, endpoints expuestos, formato de identidad interna basada en `sub`/`permissions`. |
| Pruebas | RS256 válido, HMAC/algoritmo no permitido, firma/issuer/audience inválidos, rutas públicas y protegidas, spoofing. |
| Aceptación | No hay clave privada en Gateway; permisos sólo proceden de JWT validado; login/refresh/MFA aplicables llegan al destino real. |
| Riesgo / rollback | Impacto en legacy; rutas explícitas, pruebas previas y reversión de despliegue autorizada. |

## G3 — Entornos, CORS y despliegue

| Campo | Definición |
|---|---|
| Objetivo | Unificar perfiles, secretos externos, red, CORS, Actuator, health checks y logging. |
| Dependencias | Orígenes Angular, política de credenciales, red Docker y disponibilidad `ms-auth`. |
| Archivos previsibles | YAML, CORS, entry point, Dockerfile, Compose y `.env.example` si corresponde. |
| Pruebas | Preflight, CORS 401/403, health limitado, DNS Docker y ausencia de secretos en logs. |
| Aceptación | Una política CORS por entorno; secretos externos; conectividad documentada. |

## G4 — Pruebas y evidencia

| Campo | Definición |
|---|---|
| Objetivo | Validar únicamente comportamientos implementados contra instancia autorizada. |
| Dependencias | Gateway y `ms-auth` activos, configuración pública JWT y cuentas de desarrollo. |
| Cobertura mínima | Health, routing, login, MFA si aplica, refresh, logout, perfil, RS256, rechazo JWT, CORS, spoofing y Docker. |
| Aceptación | Evidencia reproducible que diferencie ejecutado, bloqueado y pendiente; sin éxito declarado sólo con mocks. |

## Orden recomendado

1. Autorizar G1 tras identificar consumidores Embargos.
2. Antes de G2, suministrar por canal seguro parámetros públicos y destino de `ms-auth`.
3. Antes de G3, acordar CORS y topología Docker.
4. Ejecutar G4 sólo con infraestructura y cuentas autorizadas.

## Resultado G2 — Integración segura con `ms-auth`

**Estado:** COMPLETADA el 2026-11-27. G3 y G4 se completaron el 2026-12-18.

- El Gateway valida únicamente JWT RS256 con `JWT_PUBLIC_KEY_BASE64` en formato Base64 de DER X.509, más `JWT_ISSUER` y `JWT_AUDIENCE`. La clave privada continúa fuera del Gateway.
- La ruta local `ms-auth` conserva el path para `/api/auth/**` y `/api/users/me`; su destino externo es `MS_AUTH_BASE_URL` y, en ausencia de esta variable, el puerto local comprobado de `ms-auth` (8081).
- Las rutas públicas son una allowlist de `POST` tomada de la configuración real de `ms-auth`; no se hizo pública la familia `/api/auth/**` completa. Las restantes rutas `/api/**`, incluido `/api/users/me`, requieren JWT válido.
- El filtro global elimina `X-User-Id`, `X-Authorities` y `X-Permissions` de todas las solicitudes. No se creó un contrato nuevo de headers internos: la identidad viaja en el bearer token validado.
- No se añadió ruta Docker hacia `ms-auth`, no se modificó CORS y no se retiraron rutas legacy; esos puntos siguen en G3 por depender de topología y consumidores confirmados.

La evidencia completa, la matriz de endpoints, pruebas y riesgos se encuentran en `06_IMPLEMENTACION_G2.md`.

## Resultado G3 — Entornos, CORS y despliegue

**Estado:** COMPLETADA y validada el 2026-12-18 en `feature/gateway-g3-integration`.

- Configuración común de rutas de autenticación y RBAC, perfiles local/Docker y red externa configurable de autenticación.
- CORS aplicado mediante Spring Security, con orígenes explícitos por entorno y credenciales desactivadas.
- Actuator limitado a health, healthcheck Docker, timeouts configurables y reintentos automáticos del transporte deshabilitados.
- `mvn clean package` con JDK 25: 19 pruebas satisfactorias, 0 fallos, 0 errores, 0 omitidas.
- Laboratorio Docker aislado con Gateway, `ms-auth` y PostgreSQL 17: health UP, routing real con login inválido HTTP 400, perfil sin JWT HTTP 401 y preflight exitoso.

Configuración, decisiones, procedimiento reproducible y riesgos en [G3 — Entornos y despliegue](../../docs/G3_ENTORNOS_Y_DESPLIEGUE.md). G4 conserva la validación funcional end-to-end de los flujos de autenticación, sesión, permisos y frontend. La compatibilidad con posibles consumidores externos de rutas heredadas debe verificarse antes de publicar en un entorno compartido.

## Resultado G4 — Integración end-to-end

**Estado:** COMPLETADA para la plataforma base de desarrollo del MVP, el 2026-12-18 en `feature/security-e2e-integration` desde G3 `6b37ef2`.

- Laboratorio Compose aislado con Gateway, `ms-auth`, PostgreSQL 17 y Mailpit; Chrome conecta a Angular 19 en `http://localhost:4200` y Gateway en 8080.
- Playwright: 9/9 pruebas satisfactorias. Regresión Angular específica: 55/55; `ms-auth`: 106/106; Gateway: 19/19. Builds Angular y Gateway exitosos.
- Se corrigió el intento de renovación al vencer un access token en el layout privado Angular; ninguna modificación de contratos HTTP.
- Se comprobó la vigencia residual de los JWT hasta su expiración, así como la revocación y rotación del refresh token. TTL efectivo de laboratorio: 25 segundos.
- La suite general Angular continúa bloqueada por siete errores históricos; mantiene el presupuesto excedido del bundle. SMTP real, recuperación de contraseña, credenciales históricas, compatibilidad externa de rutas retiradas y política de revocación inmediata siguen pendientes para producción.

Procedimiento, pruebas, limitaciones y dictamen de aceptación en [G4 — Seguridad end-to-end](../../../front-embargos/docs/SECURITY_E2E_G4.md).
