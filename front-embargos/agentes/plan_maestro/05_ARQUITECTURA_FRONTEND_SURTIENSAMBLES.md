# Fase 1 — Arquitectura Frontend Surtiensambles

**Fecha de revisión:** 2026-12-01  
**Estado:** propuesta arquitectónica aprobable; no se modificó código Angular, dependencias, `ms-auth` ni `ms-gateway-em` en esta fase.  
**Alcance:** evolución gradual de `front-embargos` hacia una aplicación administrativa de Surtiensambles. Esta fase no implementa autenticación, dashboard ni módulos ERP.

## 1. Contexto y límites

La arquitectura de integración aprobada es:

```text
Navegador / Angular
        |
        | HTTP(S) — URL pública del Gateway
        v
ms-gateway-em :8080
        |
        +-- /api/auth/**, /api/users/me --> ms-auth
        +-- futuros prefijos de otros microservicios --> servicios propietarios
```

El frontend nunca debe invocar `ms-auth` ni ningún otro microservicio desde un componente, servicio de funcionalidad o archivo de ambiente mediante una URL propia. El Gateway es la frontera de integración del frontend.

La fuente de verdad temporal de contratos de autenticación continúa siendo [03_MATRIZ_CONTRATOS_AUTH.md](03_MATRIZ_CONTRATOS_AUTH.md). Esta arquitectura no convierte en contrato estable los endpoints de Embargos que aún permanecen en el código heredado.

## 2. Verificación de configuración e integración

### 2.1 Gateway observado

En `ms-gateway-em/src/main/resources/application.yml`, inspeccionado el 2026-12-01:

| Elemento | Configuración observada | Decisión arquitectónica |
| --- | --- | --- |
| Puerto local | `8080` | El ambiente local del frontend debe referenciar la URL pública `http://localhost:8080`. |
| Ruta de autenticación | `Path=/api/auth/**,/api/users/me` | Es el único prefijo de autenticación que el frontend nuevo consumirá. |
| Destino local | `${MS_AUTH_BASE_URL:http://localhost:8081}` | Detalle interno del Gateway; no se replica en Angular. |
| Seguridad Gateway | Login, refresh, MFA, registro y recuperación declarados públicos; el resto de `/api/**` requiere JWT | El interceptor debe adjuntar Bearer sólo a solicitudes protegidas del Gateway. |
| CORS local | Origen permitido `http://localhost:4200`, métodos y cabeceras explícitos, credenciales permitidas | Es apto como punto de partida para desarrollo directo, sujeto a prueba en ejecución. |

**Riesgo de despliegue:** `application-docker.yml` del Gateway inspeccionado conserva rutas heredadas y no declara la ruta `ms-auth`; además comenta que esa ruta se resolvería en una tarea posterior. La integración por Gateway está definida para perfil local, pero no está verificada ni completa para Docker. No se corrige en esta fase porque pertenece al Gateway.

### 2.2 Contrato de autenticación a aislar

El adaptador de autenticación deberá usar, mediante el Gateway:

| Operación | Ruta pública Gateway | Observación |
| --- | --- | --- |
| Login | `POST /api/auth/login` | Devuelve tokens o `mfaRequired` con `challengeId`. |
| Verificar MFA | `POST /api/auth/mfa/verify` | Flujo público; código de seis dígitos validado por backend. |
| Reenviar MFA | `POST /api/auth/mfa/resend` | Sólo se presenta cuando el servidor haya requerido MFA. |
| Refresh | `POST /api/auth/refresh` | Recibe `refreshToken` en el cuerpo y rota el par de tokens. |
| Logout | `POST /api/auth/logout` | Requiere Bearer y `refreshToken`; revoca la sesión. |
| Perfil | `GET /api/users/me` | Requiere Bearer; hidrata la identidad visual. |

No deben consumirse los endpoints heredados `/v1/auth/**`, `tokenClasic`, `preAuthorizationRole` ni `verify-otp-clasic` desde el nuevo núcleo.

## 3. Diagnóstico de la arquitectura actual

El proyecto usa Angular 19, TypeScript estricto, Angular Material, componentes standalone y carga diferida de componentes. `app.config.ts` registra `HttpClient` y un interceptor basado en DI. El código, no obstante, mezcla esa base moderna con módulos y flujos de un portal anterior.

| Área | Estado actual | Clasificación | Decisión |
| --- | --- | --- | --- |
| Bootstrap Angular, standalone y lazy loading | `bootstrapApplication`, `provideRouter`, `loadComponent` y componentes standalone | REUTILIZABLE | Mantener y normalizar como convención. |
| `core/` y `shared/` | Estructura inicial útil, pero mezcla responsabilidades de seguridad y dominio anterior | REUTILIZABLE CON CAMBIOS | Reorganizar gradualmente por responsabilidad, sin reutilizar contratos heredados. |
| `layout/` | Header, sidebar, footer y shell existentes | REUTILIZABLE CON CAMBIOS | Conservar sólo como referencia visual/técnica; rediseñar navegación sin apariencia ni menú de Embargos. |
| Formularios | Formularios reactivos, validadores y señales en algunos componentes | REUTILIZABLE | Usar para autenticación y futuras features. |
| `AuthService`, interceptor, guard e idle service | Implementan el contrato `/v1/auth`, JWT `jwt/status`, cookie esperada y `localStorage`; el guard no está asociado a rutas privadas | REUTILIZABLE CON CAMBIOS | Sustituir por núcleo de sesión y adaptador del contrato real. |
| Rutas actuales | Incluyen login, registro, OTP, dashboard, productos de demostración y procesos de Embargos | ESPECÍFICO DE EMBARGOS / OBSOLETO | El router nuevo sólo expondrá las rutas aprobadas; no borrar en esta fase. |
| Servicios HTTP de features | Se conectan a prefijos y flujos de Embargos | ESPECÍFICO DE EMBARGOS | Aislar del shell y no conectar al MVP. |
| Componentes PDF, cargue y verificación | Posible utilidad técnica, pero están acoplados a documentos, radicados y procesos heredados | PENDIENTE DE VALIDAR | Evaluar individualmente cuando exista necesidad de negocio. |
| Manejo de errores | Servicio propio, mensajes locales y varios `console.log` | REUTILIZABLE CON CAMBIOS | Centralizar errores HTTP y eliminar trazas de datos/flujo sensible al implementar. |
| Ambientes | `environment.ts` y producción declaran `production: true`, importaciones directas de `environment.production`, URL y endpoints heredados dispersos | OBSOLETO | Reemplazar por un único contrato tipado de configuración por ambiente. |
| Tema y estilos | Tema Material oscuro y tokens CSS del portal previo | PENDIENTE DE VALIDAR | Retener sólo infraestructura Material; no adoptar una identidad visual hasta tener lineamientos de marca. |
| Pruebas | Mayormente smoke tests; varias referencias no concuerdan con clases actuales | REUTILIZABLE CON CAMBIOS | Reescribir las pruebas críticas de auth, interceptor y guard antes de declarar cobertura. |

### 3.1 Hallazgos de seguridad a corregir en la fase de implementación

- El token de acceso se persiste actualmente en `localStorage`; el token temporal OTP se persiste en `sessionStorage`.
- El flujo actual espera cookies de refresh, pero el contrato inspeccionado de `ms-auth` devuelve `refreshToken` en JSON.
- El `authGuard` existe, pero no está asignado en las rutas protegidas.
- El logout de header invoca un `Observable` sin suscripción, por lo que no garantiza revocación ni limpieza.
- Hay trazas `console.log` en servicios y componentes, incluso en rutas relacionadas con procesos y seguridad.

## 4. Arquitectura objetivo

### 4.1 Diagrama de componentes

```text
                                    +--------------------------+
                                    |        ms-gateway-em     |
                                    | URL pública por ambiente |
                                    +------------+-------------+
                                                 |
                                                 v
+----------------------- Angular ----------------+-----------------------+
|                                                                         |
|  Public layout      Features/auth          Core/auth                   |
|  login / MFA   -->  componentes UI     -->  AuthFacade / SessionStore  |
|                                                |                        |
|                                                v                        |
|                                          AuthApiAdapter                 |
|                                                |                        |
|  Private layout     Feature routes       Core/http                      |
|  header/sidebar --> dashboard, ERP  --> interceptors, ApiError mapper  |
|       ^                    |                     |                     |
|       |                    +---------- Router / guards ----------------+
|       |                                                                 |
|  Shared: UI sin dominio, directivas, pipes, tipos realmente comunes     |
+-------------------------------------------------------------------------+
```

Dependencias permitidas: `features -> core/shared`; `core` no depende de `features`; `shared` no depende de `core` ni de un dominio ERP; los componentes no conocen URLs, DTOs HTTP ni almacenamiento de tokens.

### 4.2 Estructura de carpetas propuesta

```text
src/app/
  core/
    config/                 # AppConfig tipado, tokens DI y construcción de URL Gateway
    auth/
      api/                  # AuthApiAdapter y DTOs de transporte privados
      application/          # AuthFacade, SessionStore y casos de interacción UI
      domain/               # Session, UserIdentity, AuthResult (sin HttpClient)
    http/                   # interceptores, ApiError y normalización de errores
    routing/                # guards y resolvers transversales
    layout/                 # shell privado y contratos de navegación
  shared/
    ui/                     # componentes visuales no dependientes de negocio
    directives/
    pipes/
    models/                 # sólo tipos transversales genuinos
    utils/
  features/
    authentication/         # login y MFA; componentes y rutas públicas
    dashboard/              # ruta privada cuando se autorice su implementación
    organization/           # futuro, lazy
    inventory/              # futuro, lazy
    catalog/                # futuro, lazy
    purchasing/             # futuro, lazy
    sales/                  # futuro, lazy
    finance/                # futuro, lazy
  app.routes.ts
  app.config.ts
```

Los directorios ERP se documentan como destinos futuros; no se crearán como carpetas vacías ni como módulos ficticios. Cada feature futura contendrá `routes`, `pages`, `components`, `application`, `data-access` y `model` sólo cuando tenga un caso de uso aprobado.

### 4.3 Responsabilidades por capa

| Capa | Responsabilidad | No debe contener |
| --- | --- | --- |
| Core/config | URL Gateway, configuración inyectable, banderas no secretas y proveedores globales | URLs en componentes ni secretos. |
| Core/auth | Estado de sesión, adaptador auth, renovación, MFA, logout, identidad y permisos visuales | Plantillas o reglas de autorización de backend. |
| Core/http | Bearer, correlación, tratamiento uniforme de `ApiError`, concurrencia de refresh | Lógica de negocio de una feature. |
| Core/routing | Guard de sesión y carga de shell privado | Autorización final de una operación. |
| Core/layout | Contenedor autenticado, navegación derivada de capacidades reales, perfil y área de contenido | Opciones de Embargos o menús de módulos no implementados. |
| Shared | UI y utilidades sin contexto de negocio | HttpClient, estado de sesión o conceptos de un dominio. |
| Features | Casos de uso, páginas y adaptadores propios de un bounded context de frontend | Acceso directo a `ms-auth`, mutación global de sesión o dependencias de otros features. |

## 5. Comunicación con el Gateway y configuración

### 5.1 Configuración por ambientes

La siguiente interfaz es el objetivo de Fase 2; no se crea código en esta fase:

```ts
interface AppConfig {
  production: boolean;
  gatewayBaseUrl: string;
  gatewayApiPrefix: '/api';
}
```

Ejemplo conceptual de desarrollo: `gatewayBaseUrl = 'http://localhost:8080'`. Producción usará la URL pública publicada por la plataforma, preferiblemente misma procedencia que la SPA (`gatewayBaseUrl = ''`) cuando Nginx y Gateway se expongan bajo el mismo origen. La elección se hará por despliegue, no por componente.

Los endpoints se agruparán en adaptadores por servicio: `AuthApiAdapter` construirá `/api/auth/*` y `/api/users/me`; una futura feature de inventario tendrá su propio adaptador y prefijo aprobado. Ningún modelo HTTP se exportará como modelo de vista si contiene decisiones de transporte.

### 5.2 CORS y proxy

La configuración local actual del Gateway permite `http://localhost:4200`, pero falta validación en ejecución. Para desarrollo se elegirá una sola opción antes de implementar:

1. consumir `http://localhost:8080` y validar el CORS del Gateway; o
2. configurar proxy de Angular a un prefijo relativo `/api`, para evitar CORS en desarrollo.

Para producción se recomienda que SPA y Gateway se sirvan bajo un origen común. CORS no se resolverá en Angular ni se abrirá con comodines. La ausencia de ruta `ms-auth` en el perfil Docker del Gateway bloquea la validación de este escenario hasta que su equipo la complete.

## 6. Estrategia de autenticación y sesión

### 6.1 Decisión propuesta

El contrato actual entrega tanto `token` como `refreshToken` en el cuerpo de respuesta. Dado que un refresh token persistido en `localStorage` o `sessionStorage` queda expuesto frente a XSS, el MVP recomendado usa **estado de sesión sólo en memoria**:

- `SessionStore` mantiene access token, refresh token, expiración, `sessionId`, identidad y permisos mientras la pestaña vive.
- Una recarga del navegador limpia la sesión y dirige a login. Es una decisión de seguridad explícita, no un fallo silencioso.
- No se escribirán tokens, OTP, contraseñas, `Authorization` ni cuerpos de auth en consola, telemetría, URL o almacenamiento web.
- Si producto exige persistencia tras recargar, la solución preferida es cambiar el contrato backend para usar cookie HttpOnly, `Secure`, `SameSite` apropiado y protección CSRF. Esa decisión requiere un cambio coordinado fuera de este frontend.

### 6.2 Flujos

```text
Login -> AuthApiAdapter -> Gateway -> ms-auth
  ├─ mfaRequired + challengeId -> pantalla MFA (challenge sólo en memoria)
  └─ tokens -> SessionStore -> cargar /api/users/me -> shell privado

Solicitud protegida -> interceptor agrega Bearer
  └─ 401 recuperable -> una sola llamada refresh
       ├─ éxito: rota estado y reintenta la solicitud original una vez
       └─ error: limpia memoria, cancela esperas y navega a login

Logout explícito -> POST /api/auth/logout con Bearer + refresh -> limpieza local siempre
```

El refresh se coordinará con una única operación compartida (`shareReplay`/estado equivalente). Solicitudes concurrentes esperarán su resultado; cada solicitud original se reintentará como máximo una vez. Login, refresh, logout, MFA y endpoints de recuperación estarán excluidos del reintento automático para evitar bucles.

Los guards protegerán rutas privadas por existencia y vigencia de sesión local, y redirigirán preservando el destino permitido. Son una medida de experiencia de usuario; Gateway y servicios continúan siendo la autoridad final. Los permisos del claim `permissions` sólo determinarán visibilidad de navegación o acciones no sensibles.

## 7. Routing, layouts e identidad visual

El router objetivo tendrá:

| Grupo | Rutas previstas | Protección |
| --- | --- | --- |
| Público | `/login`, `/mfa` | Sin Bearer; MFA sólo tras desafío en memoria. |
| Privado | shell con `/dashboard` cuando se implemente | `sessionGuard`; layout privado. |
| Errores | `not-found`, acceso no autorizado si se requiere | Sin revelar datos de seguridad. |

Se preservará lazy loading con `loadComponent`/`loadChildren` por feature. Para funcionalidades ERP se preferirán rutas de feature independientes, cargadas bajo el layout privado y sólo cuando exista implementación real.

La propuesta visual no define marca ni reutiliza la apariencia de Embargos:

- Layout público: superficie de autenticación independiente, sobria y responsive.
- Layout privado: barra superior con identidad del usuario, lugar reservado para selector de sede sólo cuando exista contrato backend, menú lateral generado de capacidades disponibles y área central con `router-outlet`.
- La navegación inicial sólo expondrá dashboard cuando esté implementado; no mostrará módulos ni métricas ficticias.
- Angular Material se conserva como base de accesibilidad y componentes. El tema actual se revisará frente a la identidad corporativa antes de reutilizarlo.

## 8. Manejo de errores y observabilidad

`Core/http` normalizará las respuestas conocidas de `ApiError` del backend a un modelo de UI seguro: mensaje apto para usuario, `status`, `code`, `correlationId` y contexto no sensible. Los mensajes técnicos no se mostrarán por defecto.

| Situación | Tratamiento objetivo |
| --- | --- |
| 400 de validación | Presentar errores de campo o mensaje de formulario. |
| 401 en endpoint protegido | Ejecutar refresh coordinado una vez; luego cerrar sesión. |
| 403 | Comunicar falta de permiso sin insinuar autorización local insuficiente. |
| 404 | Mostrar recurso no encontrado sin detalles internos. |
| 429 / 5xx / red | Mensaje transitorio, posibilidad de reintento manual cuando corresponda. |
| Error inesperado | Handler global registra sólo diagnóstico sanitizado; nunca token, contraseña, OTP ni cuerpo de auth. |

Se propagará `X-Correlation-Id` únicamente si el diseño de observabilidad lo requiere y con UUID generado por cliente; no se usarán `console.log` como trazabilidad de producción.

## 9. Aislamiento del dominio Embargos

La migración será progresiva y aditiva. Las rutas, servicios, modelos y pantallas relativas a oficios, embargos, desembargos, reiteraciones, traslados, verificaciones, radicados, demandados y endpoints heredados se clasifican **ESPECÍFICO DE EMBARGOS**. No entrarán al router, menú, contratos, modelos compartidos ni documentación funcional de Surtiensambles.

No se borran durante Fase 1. Antes de retirarlos en una fase posterior se deberá identificar consumidores, obtener autorización y ejecutar pruebas de regresión. Cualquier utilidad técnica candidata (visor PDF, carga de archivos o diálogo) se extraerá sólo tras revisar que no arrastra nombres, reglas, modelos ni endpoints del dominio anterior.

## 10. Preparación para evolución ERP

La frontera por feature permitirá añadir, cuando sus contratos estén definidos y sus equipos lo autoricen: organización/sedes, tiendas/bodegas, catálogo, presentaciones y unidades de medida, inventario, compras, proveedores, clientes, precios, pedidos, ventas, traslados, POS, facturación y finanzas.

Cada feature nueva deberá:

1. declarar su dueño backend y prefijo Gateway aprobado;
2. tener modelos de dominio/UI propios y adaptador de datos aislado;
3. exponer rutas lazy protegidas por sesión y, cuando aplique, visibilidad por permisos;
4. no compartir estado mutable con otra feature fuera de contratos en `core`;
5. aportar pruebas de adaptador, componentes, rutas y manejo de errores.

No se crea una capa genérica de estado global para todo el ERP. Signals locales serán la opción inicial de estado de vista; estado compartido se incorporará sólo cuando un caso de uso real justifique una fachada/store de feature.

## 11. Decisiones técnicas y justificación

| Decisión | Justificación |
| --- | --- |
| Standalone + lazy loading | Ya es la base funcional de Angular 19 y reduce acoplamiento/carga inicial. |
| Gateway como único origen de APIs | Oculta topología interna, centraliza seguridad, CORS, rutas y evolución de servicios. |
| Adaptadores por servicio | Evita URLs y DTOs de transporte en componentes; facilita cambios de Gateway o contrato. |
| Sesión en memoria | Minimiza exposición de refresh token mientras el backend lo entregue en JSON. |
| Guard + autorización de servidor | El guard mejora navegación; nunca sustituye la autorización de Gateway/microservicio. |
| Feature folders bajo `features/` | Alinea el frontend con bounded contexts y evita un directorio de servicios global sin dueño. |
| No crear módulos ERP vacíos | Mantiene la arquitectura honesta y evita dependencias ficticias. |

## 12. Riesgos, dependencias y decisiones pendientes

| Prioridad | Riesgo o dependencia | Acción necesaria |
| --- | --- | --- |
| Crítica | La ruta `ms-auth` no aparece en el perfil Docker del Gateway | Completar y validar la configuración Docker en el proyecto Gateway antes de pruebas integradas. |
| Crítica | No se validó Gateway + `ms-auth` en ejecución | Levantar una instancia local autorizada y usar cuentas de prueba no productivas. |
| Alta | Refresh token devuelto a JavaScript | Confirmar aceptación de sesión sólo en memoria o acordar cookie HttpOnly con backend. |
| Alta | Frontend y otros proyectos comparten árbol Git con cambios locales no consolidados | Mantener las modificaciones futuras limitadas al frontend y revisar diff antes de cada fase. |
| Alta | Código heredado usa contratos de Embargos incompatibles | No conectarlo ni exponerlo desde el nuevo shell. |
| Media | Pruebas existentes son mayormente smoke tests y hay dependencias Angular ausentes en el entorno actual | Restaurar dependencias sólo con autorización y reemplazar pruebas críticas en fase de implementación. |
| Media | CORS local existe en el Gateway, pero no fue probado de punta a punta | Validarlo contra `localhost:4200` o decidir proxy Angular. |
| Baja | No hay lineamientos de marca aprobados | Limitarse a una estructura accesible y neutral hasta contar con ellos. |

## 13. Plan de implementación por fases posteriores

1. **Fase 2 — Fundaciones y conectividad:** confirmar perfil local del Gateway, CORS/proxy, contrato de sesión y política de refresh; definir configuración tipada y base de pruebas sin tocar módulos ERP.
2. **Fase 3 — Núcleo de autenticación:** implementar adaptador Gateway, `SessionStore`, `AuthFacade`, interceptor, guard, normalización de errores y pruebas unitarias de concurrencia/expiración.
3. **Fase 4 — Flujos públicos y shell:** implementar login y MFA contra contrato validado, layout público/privado, logout y dashboard mínimo sólo si recibe autorización específica.
4. **Fase 5 — Retiro controlado de exposición Embargos:** sacar las rutas y menú heredados del shell; conservar temporalmente el código aislado, con inventario de consumidores y plan de retiro autorizado.
5. **Fases ERP:** incorporar una feature por vez, partiendo de contrato Gateway, casos de uso, diseño y pruebas; no adelantar módulos sin requisito de negocio.

## 14. Evidencia y archivos relacionados

- [01_DIAGNOSTICO_FRONTEND.md](01_DIAGNOSTICO_FRONTEND.md): inventario y clasificación inicial.
- [02_DIAGNOSTICO_MS_AUTH.md](02_DIAGNOSTICO_MS_AUTH.md): alcance técnico de autenticación.
- [03_MATRIZ_CONTRATOS_AUTH.md](03_MATRIZ_CONTRATOS_AUTH.md): contratos observados de `ms-auth`.
- [04_RIESGOS_Y_BLOQUEOS.md](04_RIESGOS_Y_BLOQUEOS.md): bloqueos identificados en la Fase 0.

No había `README.md` ni archivo de seguimiento dentro de `agentes/plan_maestro/` al iniciar esta fase; por ello no se creó documentación duplicada. Este documento continúa la secuencia del plan maestro.
