# Diagnóstico del frontend existente

**Fase:** 0 — diagnóstico sin modificación de código fuente  
**Fecha:** 2026-11-27  
**Estado:** COMPLETADA (evidencia estática); la integración en ejecución queda BLOQUEADA.

## Alcance y evidencia

Se inspeccionaron `package.json`, `package-lock.json`, `angular.json`, `tsconfig*`, `src/`, los ambientes, rutas, núcleo de autenticación, pruebas, estilos, Docker/Nginx/Compose y README. No se encontraron los documentos solicitados por el prompt `agentes/1. contexto_estado.md` ni `agentes/2. orquestacion.md`; tampoco existía `agentes/plan_maestro/`.

El directorio `front-embargos` no es un repositorio Git independiente: comparte el repositorio raíz `C:\proyectos\gitproyectos\surtiensambles`, rama `main`. Al inicio de la tarea, el árbol raíz contenía modificaciones y archivos no rastreados de varios componentes, incluido el frontend y `ms-auth`. No se revirtió ni editó ninguno de esos cambios. Estos cuatro documentos son la única modificación de esta fase y no cambian código de aplicación.

## Estado técnico observado

| Área | Hallazgo sustentado |
|---|---|
| Framework | Angular 19.2.18 instalado; CLI 19.2.19 y TypeScript 5.7.3. `bootstrapApplication` y componentes standalone están en uso. |
| Compilación | `strict`, `strictTemplates`, `strictInjectionParameters` y demás verificaciones TypeScript están configuradas. No se ejecutó build en Fase 0. |
| UI | Angular Material 19 y formularios reactivos. Hay un tema oscuro global acoplado al portal anterior. |
| Rutas | `app.routes.ts` carga login, registro, OTP, layout y módulos heredados. `authGuard` existe pero no está asociado a ninguna ruta: las rutas privadas son navegables sin guard. |
| HTTP | `HttpClient` e interceptor DI están configurados. El interceptor intenta refrescar ante 401, pero usa el contrato legado. |
| Ambientes | Ambos archivos de ambiente tienen `production: true`. Servicios centrales importan explícitamente `environment.production`, incluso en desarrollo. |
| Despliegue | Docker construye `dist/angular-login/browser`; Nginx solo entrega la SPA y no hace proxy de `/api` a `ms-auth`. Compose publica la SPA como `localhost:4200`. |
| Pruebas | Hay pruebas de creación de componentes y servicios. Varias pruebas núcleo importan símbolos inexistentes (`authInterceptor`, `IdleServiceService`, `LasRoutesService`), por lo que requieren corrección antes de considerarlas evidencia válida. |

## Contrato heredado actualmente cableado

`AuthService` apunta a `http://localhost:8080/v1/auth` y utiliza `/tokenClasic`, `/preAuthorizationRole`, `/verify-otp-clasic`, `/refresh` y `/logout`. Espera campos `jwt`, `status`, `message`, `tempToken` y una cookie HttpOnly de refresh. Ninguna de esas rutas ni ese DTO corresponde al `ms-auth` inspeccionado.

El acceso se guarda en `localStorage` bajo `auth_token`; el OTP temporal se guarda en `sessionStorage`. El sidebar interpreta un claim `authorities` como cadena de roles. El JWT de `ms-auth` no emite ese claim; emite `permissions` como arreglo y tampoco incluye nombre de usuario. Estos comportamientos no se pueden reutilizar para el MVP sin cambio.

Problemas relevantes del flujo legado:

- `HeaderComponent.logout()` invoca un `Observable` sin suscribirse; por tanto la petición de logout y la limpieza asociada no se ejecutan.
- La URL raíz del login limpia siempre la sesión local.
- El interceptor excluye las rutas antiguas, no las rutas reales de `ms-auth`.
- El temporizador denominado *idle* realmente vence la sesión antes del `exp` del JWT; no aplica el `idleTimeoutMs` configurado.
- Las opciones de menú y rutas no implementadas se apoyan en roles ficticios/legados y no constituyen autorización de backend.

## Clasificación para Surtiensambles

| Clasificación | Elementos | Decisión |
|---|---|---|
| REUTILIZABLE | Bootstrap standalone, Angular 19, configuración estricta TypeScript, Angular Material, formularios reactivos, `RouterOutlet`, componentes genéricos de botón/tarjeta/spinner/diálogo tras revisión visual. | Mantener como base técnica; no arrastrar contratos ni lenguaje de Embargos. |
| REUTILIZABLE CON CAMBIOS | `app.config.ts`, layout, header, sidebar, servicio de errores, interceptor, guard, servicio de última ruta, login/OTP y Docker/Nginx. | Reescribir contra los contratos de la matriz y una configuración `authBaseUrl` por ambiente. |
| ESPECÍFICO DE EMBARGOS | Rutas, pantallas, modelos y servicios de cargue/clasificación/lectura/verificación de oficios; módulos de embargos, desembargos y reiteraciones; modelos de demandados, radicados, entes y documentos; endpoints `/flowdocuments`, `/verificacion`, `/process`, `/catalogos*`. | Aislar del shell de Surtiensambles. No reutilizar sus reglas, nombres ni APIs. |
| OBSOLETO | Endpoints `/v1/auth/*` heredados, modelo `AuthResponse` legado, perfiles/roles `ROLE_Admin`, `ROLE_User`, `ROLES_Soporte`, productos y clientes de demostración sin contratos disponibles, `register` vacío, módulos `orders` sin integración. | No conectar ni presentar como funcionalidad de Surtiensambles. |
| PENDIENTE DE VALIDAR | Componentes genéricos de PDF/carga de archivo/diálogos, `pdfjs-dist` y visores PDF, tema visual/activos de marca, cualquier consumidor de las APIs heredadas. | Revisar sólo cuando exista necesidad de negocio de Surtiensambles. |

## Implicaciones de arquitectura

La base apropiada es conservar Angular 19 y sus capacidades standalone, pero sustituir el núcleo heredado por una capa `core/auth` independiente del transporte: contratos TypeScript derivados de `ms-auth`, adaptador HTTP, fachada de sesión, guard, interceptor y tratamiento normalizado de `ApiError`.

El dashboard inicial deberá ser una única ruta privada sin métricas ni módulos ficticios. La navegación se limitará a opciones realmente disponibles y podrá usar el claim `permissions` únicamente para visibilidad; la autorización definitiva seguirá siendo responsabilidad del backend.

No se ha modificado código, rutas, dependencias, Docker ni estilos en esta fase.
