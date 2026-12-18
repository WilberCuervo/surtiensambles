# Riesgos, bloqueos y propuesta de integración

**Fase:** 0  
**Estado:** EN REVISIÓN DEL USUARIO — no se iniciará Fase 1 sin autorización.

## Bloqueos y riesgos

| Prioridad | Hallazgo | Evidencia | Impacto | Acción requerida |
|---|---|---|---|---|
| CRÍTICA | CORS no configurado y navegador en otro origen | No hay `CorsConfiguration` ni `@CrossOrigin` en `ms-auth`; Angular dev sirve en 4200 y `ms-auth` en 8081. | Las llamadas browser → backend serán bloqueadas. | Autorizar CORS explícito en `ms-auth` **o** autorizar proxy de desarrollo/Nginx en el frontend. No se resuelve desde TypeScript. |
| CRÍTICA | `ms-auth` no estaba disponible durante la comprobación | `Test-NetConnection localhost:8081` devolvió `False`. | No se validaron login, CORS, MFA, refresh, logout ni perfil en vivo. | Levantar instancia autorizada y proporcionar origen/URL no sensible. |
| CRÍTICA | Contrato frontend heredado incompatible | Usa `localhost:8080/v1/auth`, `tokenClasic`, `jwt`, `status`, cookies; `ms-auth` usa `/api/auth`, `token`, `refreshToken` en JSON. | La autenticación actual no funciona contra `ms-auth`. | Sustituir el núcleo auth solamente tras autorizar Fase 1/3. |
| ALTA | Refresh token llega a JavaScript | `AuthResponse` devuelve `refreshToken`; backend no emite cookie HttpOnly. | Persistir en local/sessionStorage expone token a XSS. | MVP recomendado: tokens sólo en memoria y cierre al recargar. Si se requiere persistencia, decidir cambio de contrato backend o aceptar riesgo documentado. |
| ALTA | Rutas privadas sin guard | `authGuard` existe pero no se asigna en `app.routes.ts`. | Navegación cliente sin control de sesión. | Proteger rutas al construir el shell nuevo. |
| ALTA | Logout actual no se ejecuta | Header no se suscribe al Observable. | Puede dejar sesiones refresh revocables activas. | Implementar cierre observable contra contrato real. |
| ALTA | Dominio Embargos incrustado | Rutas, modelos, servicios y menú contienen procesos y vocabulario del dominio anterior. | Riesgo de conservar conceptos prohibidos en Surtiensambles. | Aislarlos del shell y no reutilizar su negocio. |
| MEDIA | MFA y correo no garantizados operacionalmente | MFA está desactivado por defecto; depende de SMTP y `OTP_PEPPER`; recuperación tiene adaptador de notificación no disponible. | No se puede prometer OTP/recovery real. | Implementar la UI MFA sólo tras prueba con configuración autorizada; no mostrar recovery como funcional. |
| MEDIA | Estado de Git compartido y en evolución | Frontend y `ms-auth` comparten repositorio; hay numerosos cambios locales preexistentes. | Riesgo de sobrescribir trabajo ajeno y de que contratos cambien. | Mantener cambios de frontend limitados; revisar diff justo antes de cada fase. |
| MEDIA | Pruebas frontend no son evidencia | Son en gran parte smoke tests y algunas referencias no coinciden con las clases actuales. | No prueban seguridad ni integración. | Reemplazar/ajustar al implementar y ejecutar pruebas reales. |
| BAJA | Sin OpenAPI y health protegido | No se encontró OpenAPI; `/actuator/health` exige autenticación. | Descubrimiento y verificación operativa limitados. | Mantener matriz como fuente temporal; evaluar OpenAPI/health en una decisión backend separada. |

## Diseño de integración propuesto

```text
Componentes de presentación
        │
        ▼
AuthFacade / SessionStore (memoria)
        │
        ▼
AuthApiAdapter (authBaseUrl configurable)
        │  HTTP + DTO reales
        ▼
ms-auth  /api/auth y /api/users/me
```

La fachada no contendrá URL, DTO HTTP ni decisiones visuales. El adaptador centralizará transporte y permitirá migrar posteriormente de `authBaseUrl = ms-auth` a un gateway sin reescribir componentes, guard ni interceptor.

Para el MVP, el interceptor agregará `Authorization` sólo a destinos configurados y el refresh se coordinará para una única solicitud en curso. Las rutas públicas serán login y MFA; dashboard será privada. Tras recibir token se consultará `/api/users/me`; los permisos del claim `permissions` se usarán sólo para visibilidad de navegación. Ante fallo de refresh o logout se eliminará el estado en memoria y se redirigirá al login.

## Cambios concretos propuestos para fases posteriores

1. Crear configuración por ambiente para `authBaseUrl`, sin URL fija en componentes, y resolver CORS/proxy antes de integrar.
2. Sustituir el `AuthService` legado por contratos TypeScript reales, `AuthApiAdapter`, `AuthFacade` y almacenamiento en memoria; no usar `localStorage` para tokens.
3. Rehacer login y OTP con `username`, `password`, `mfaRequired`, `challengeId` y los DTO reales; incluir reenvío sólo cuando el backend operativo lo confirme.
4. Implementar interceptor, refresh rotatorio coordinado, guard de rutas y cierre de sesión con los endpoints de esta matriz.
5. Crear layout público/privado sobrio y dashboard sin datos ficticios; retirar del menú todas las opciones de Embargos sin borrar módulos heredados en la primera entrega.
6. Adaptar error handling a `ApiError`; eliminar logs/debuggers de flujos de seguridad.
7. Reescribir pruebas unitarias de auth, guard e interceptor y ejecutar pruebas E2E contra una instancia `ms-auth` autorizada.

## Decisiones pendientes antes de implementación

1. Elegir la solución de conectividad: CORS en `ms-auth` o proxy de desarrollo/Nginx en el frontend.
2. Confirmar que el comportamiento aceptado del MVP sea perder sesión tras recargar, para no persistir refresh tokens en JavaScript. Si no lo es, se requiere cambiar el contrato de `ms-auth`, fuera del alcance actual.
3. Proveer una instancia local autorizada de `ms-auth` y cuentas de desarrollo no sensibles para las pruebas reales.
4. Confirmar si registro, verificación de correo, MFA y recuperación de contraseña forman parte de este MVP. Con la evidencia actual, sólo login, MFA condicional, perfil, refresh y logout son candidatos a integración.
