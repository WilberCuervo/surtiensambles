# Cierre Fase 2A.3 — Decisiones aprobadas y preparación siguiente fase

**Fecha:** 2026-12-01  
**Estado:** cierre arquitectónico completado. No se implementó funcionalidad ni se modificó código/configuración fuera de esta documentación.

## 1. Resumen ejecutivo

La arquitectura objetivo Angular → Gateway → `ms-auth` se mantiene. La ruta local de autenticación y el preflight CORS del Gateway recibieron validación HTTP no destructiva; no se validó una sesión real. Se cerraron las decisiones de sesión MVP y retención de operaciones offline. La recomendación es **APTO CON CONDICIONES para Fase 2B**, porque el shell visual puede avanzar sin integrar login, pero debe preservar las fronteras ya acordadas.

## 2. Decisiones aprobadas por el usuario

| Tema | Decisión aprobada | Consecuencia |
| --- | --- | --- |
| Arquitectura | Angular consume sólo Gateway | Ningún componente Angular invoca `ms-auth` directo. |
| Sesión MVP | Tokens sólo en memoria | No persistir access/refresh token en Web Storage, IndexedDB o caché. |
| Recarga | Reautenticación obligatoria | Sesión no se restaura después de recargar. |
| Refresh | Sólo durante sesión activa y conectada | Respetar rotación existente y coordinar una única solicitud. |
| Cookies | No usar HttpOnly en MVP | Evolución futura, no bloqueo de Fase 2B. |
| Offline | Nivel 2 | Consultas descargadas e intenciones pendientes; backend confirma. |
| Logout con pendientes | Conservar por dueño | No borrar automáticamente ni habilitar a otro usuario. |

## 3. Hallazgos técnicos y estado de conectividad

- Gateway configura `8080`, `/api/auth/**` y `/api/users/me` hacia `${MS_AUTH_BASE_URL:http://localhost:8081}`.
- `ms-auth` configura `8081`, emite JWT RS256 y expone los endpoints de auth/perfil documentados.
- Preflight `OPTIONS` en Gateway para login devolvió `200` con origen `http://localhost:4200`, métodos y credenciales permitidas.
- Login y refresh con cuerpo vacío devolvieron `400` por Gateway; perfil sin Bearer y logout sin Bearer devolvieron `401`. Es evidencia de ruta, validación y protección, no de autenticación exitosa.
- No se ejecutaron login válido, MFA, refresh válido, perfil autenticado ni logout válido porque no se suministraron credenciales locales autorizadas ni se expusieron tokens.

## 4. Gateway, puertos y Docker

| Hallazgo | Estado | Acción futura |
| --- | --- | --- |
| Ruta local `ms-auth` | Parcialmente validada por HTTP | Validar sesión real con cuenta de prueba. |
| CORS Gateway local | Parcialmente validado por preflight | Probar desde Angular cuando exista integración. |
| `reader` y `ms-auth` con destino local `8081` | Riesgo abierto | Asignar puertos/destinos inequívocos por infraestructura/Gateway. |
| Perfil Docker | No contiene ruta `ms-auth` | Añadir ruta/destino de red en trabajo autorizado de Gateway. |
| Listener local | HTTP responde, pero el listado de listeners no identificó proceso dueño | Verificar en el entorno que hospeda los servicios. |

## 5. Compatibilidad Angular–ms-auth

El frontend actual no es compatible: consume `/v1/auth/*`, espera campos `jwt/status/tempToken`, pretende refresh por cookie, guarda access token en `localStorage`, guarda OTP temporal en `sessionStorage`, interpreta `authorities` y no aplica guard a las rutas actuales. `ms-auth` usa `/api/auth/*`, `token`, `refreshToken`, `challengeId`, `mfaRequired` y `permissions`; también exige refresh en el cuerpo. La adaptación queda deliberadamente para Fase 3.

## 6. Política de sesión y offline cerrada

La sesión en memoria es compatible con el contrato actual de `ms-auth`; al vencerse sin conectividad se bloquean sincronización y acciones online. La cola offline no contiene tokens, contraseñas ni OTP. Cada entrada se vinculará a `ownerUserId` estable de `/api/users/me`, consistente por inspección con el `sub` numérico del JWT.

Logout conserva outbox del dueño pero borra estado de sesión. El usuario original debe autenticarse otra vez para sincronizar; otro usuario no puede acceder a esos datos. Desactivación, revocación, pérdida de permiso o antigüedad de la operación requieren validación backend y transición a fallo/conflicto/revisión, nunca confirmación local.

## 7. Riesgos abiertos y acciones antes de Fase 3

1. Resolver la configuración local potencialmente ambigua de `8081` y completar la ruta Docker de `ms-auth`.
2. Definir/validar variables JWT equivalentes entre Gateway y `ms-auth` sin documentar secretos.
3. Proveer entorno autorizado y cuenta de prueba para comprobar login, MFA cuando aplique, refresh rotatorio, perfil y logout.
4. Diseñar contratos de sincronización por microservicio dueño: idempotency key, respuesta de conflicto, versiones y autorización por operación.
5. Autorizar posteriormente Fase 3 para sustituir el núcleo Angular heredado; Fase 2A.3 no lo implementa.

## 8. Evaluación de preparación para Fase 2B

**Resultado: APTO CON CONDICIONES.**

Condiciones para identidad visual y shell, no bloqueantes de esa fase:

- Mantener separación público/privado, `core`, `shared` y `features` definida en el documento 05.
- No exponer rutas ni menús de dominio heredado en el nuevo shell.
- No incorporar URL directa a microservicios ni contratos `/v1/auth/*` en componentes nuevos.
- Conservar el árbol de trabajo existente y limitar cambios futuros al frontend autorizado.

Bloqueantes sólo para la integración de autenticación de Fase 3, no para el shell visual: ruta Docker, ambigüedad de `8081`, validación JWT de ambiente y prueba con sesión real.

## 9. Criterios de aceptación de la Fase 2A

- [x] Arquitectura Gateway como punto de entrada documentada.
- [x] Contratos reales de `ms-auth` inspeccionados y diferencias Angular registradas.
- [x] Política de sesión MVP decidida y sin persistencia de tokens.
- [x] Política de conservación/aislamiento de pendientes por usuario documentada.
- [x] Nivel 2 offline con idempotencia, conflicto y límites documentados.
- [x] Pruebas HTTP no destructivas ejecutadas y diferenciadas de la inspección estática.
- [x] Riesgos de puerto y Docker preservados como pendientes, no declarados corregidos.
- [x] Evaluación explícita para Fase 2B entregada.

No existe índice `README.md` ni archivo de seguimiento dentro de `agentes/plan_maestro/`; no se creó uno para evitar duplicar documentación.
