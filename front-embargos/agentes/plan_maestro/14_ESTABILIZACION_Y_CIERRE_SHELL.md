# 14. Estabilización y cierre del shell visual

**Fase:** 2B.2  
**Estado:** **BLOQUEADA para cierre de aceptación** por la imposibilidad del entorno de iniciar Chrome/Karma. El código del shell, sus builds y la compilación TypeScript de sus pruebas sí están validados.  
**Alcance:** estabilidad visual y pruebas del shell; no incluye autenticación, backend ni capacidades offline.

## 1. Hallazgos iniciales

1. La compilación de producción de 2B.1 intentaba recuperar Roboto desde `fonts.googleapis.com` para inlinearla y fallaba sin red.
2. El proyecto no tenía pruebas específicas y aislables para las rutas/componentes del shell nuevo.
3. La suite heredada no compila por imports/clases desalineados y una plantilla legacy ausente. No fue alterada.
4. La inspección del shell confirmó breakpoints existentes, foco visible, controles etiquetados y ausencia de acoplamientos de autenticación en el código nuevo.

## 2. Soluciones implementadas

### Tipografía y compilación independiente de red

- Se eliminó del `index.html` la carga remota de **Roboto**.
- La tipografía del shell (`--st-font`) y del bloque legacy `.app-enterprise` ahora usa una pila local: `Segoe UI`, `system-ui`, `-apple-system`, `BlinkMacSystemFont` y `Arial`.
- En `angular.json`, la optimización de producción define `fonts: false`. Por tanto, Angular no descarga ni inlinea fuentes durante el build.
- La referencia externa a Material Icons permanece por compatibilidad de iconografía existente; no es la tipografía de interfaz del shell y el build ya no hace una solicitud de red por ella. Su sustitución por iconos locales es una mejora futura separada.
- El `@import` de Inter encontrado en `styles.scss` está dentro de un comentario y no es activo.

### Pruebas dedicadas al shell

Se añadió el target `angular-login:test-shell`, con:

- `tsconfig.shell.spec.json`: incluye sólo `*.shell.spec.ts`.
- `karma.shell.conf.cjs`: launcher aislado para Chrome con perfil local de Karma y opciones de GPU conservadoras.
- Pruebas para portal público, dashboard, sidebar, apertura/cierre móvil y navegación entre `/` y `/app/dashboard`.

El target no modifica ni omite la suite heredada general. Su objetivo es permitir ejecutar de forma independiente los tests nuevos cuando el navegador del entorno esté operativo.

## 3. Archivos modificados o creados

| Archivo | Propósito |
|---|---|
| `src/index.html` | Retira la importación remota de Roboto. |
| `src/styles.scss` | Sustituye las pilas tipográficas por fuentes del sistema. |
| `angular.json` | Desactiva inlining de fuentes en producción y agrega `test-shell`. |
| `tsconfig.shell.spec.json` | Compilación limitada a pruebas del shell. |
| `karma.shell.conf.cjs` | Ejecución aislada de Karma para shell. |
| `src/app/features/auth/access-portal/access-portal.shell.spec.ts` | Portal público y acceso demostrativo. |
| `src/app/features/dashboard/dashboard/dashboard.shell.spec.ts` | Seis tarjetas y ausencia explícita de métricas. |
| `src/app/layouts/private-layout/private-sidebar.shell.spec.ts` | Dashboard disponible y módulos futuros no navegables. |
| `src/app/layouts/private-layout/private-layout.shell.spec.ts` | Apertura/cierre del panel móvil y conservación del contenido. |
| `src/app/shell/shell-routes.shell.spec.ts` | Navegación pública/privada lazy. |
| Este documento | Cierre técnico de fase. |

No existe `README.md` en `agentes/plan_maestro`; no se creó un índice duplicado.

## 4. Validación responsive y accesibilidad

### Responsive por inspección de implementación

| Ancho | Comportamiento revisado |
|---|---|
| 360 px y 390 px | Paddings reducidos; header compacto; dashboard de una columna; sidebar móvil superpuesto de máximo `86vw`. |
| 768 px | Sidebar móvil con backdrop; contenido independiente debajo del header; cuadrícula de dos tarjetas. |
| 1024 px | Sidebar de escritorio; contenido con `min-width: 0`; tres tarjetas dentro del ancho disponible. |
| 1440 px | Sidebar expandido/colapsable; dashboard limitado a 1320 px y cuadrícula de tres columnas. |

Los breakpoints revisados son `540px`, `640px`, `900px` y `1000px`. La estructura usa `minmax(0, 1fr)`, `min-width: 0`, grid adaptable y overlay móvil para prevenir que el panel o las tarjetas oculten el contenido. No fue posible una captura empírica a cada viewport: el navegador integrado no estuvo disponible y Chrome local no logra iniciar (ver sección 5).

### Accesibilidad básica

- Layouts usan `header`, `nav`, `main`, `section`, encabezados y `router-outlet` de forma semántica.
- Hay un único encabezado principal visible en el portal; el dashboard inicia con `h2` bajo el encabezado de la aplicación.
- Botones de menú, cierre y navegación futura poseen nombres accesibles.
- Los iconos decorativos están marcados `aria-hidden`; no se agregaron ARIA redundantes.
- `:focus-visible` global y estados de foco/hover del sidebar son visibles.
- Los estados activo y futuro se comunican mediante texto, etiqueta y color, no sólo color.

## 5. Pruebas y compilaciones

| Validación | Resultado | Evidencia |
|---|---|---|
| Build desarrollo | Correcto | `npm run build -- --configuration development` generó los chunks lazy público, privado y dashboard. |
| Build producción | Correcto con advertencia heredada | `npm run build` finalizó sin solicitar Google Fonts. Mantiene una advertencia de presupuesto inicial: 857.39 kB frente a 500 kB. |
| Compilación TypeScript de pruebas shell | Correcta | `npx tsc -p tsconfig.shell.spec.json --noEmit` finalizó correctamente. |
| Ejecución tests shell en Karma | Bloqueada por entorno | `npx ng run angular-login:test-shell --watch=false --progress=false` compila las specs y arranca Karma, pero Chrome falla antes de cargar pruebas con `GPU process isn't usable` y bloqueo de `GPUPersistentCache`. También falló el launcher visible. |
| Suite heredada | Pendiente heredado | `npm test` falla antes de ejecutar por imports/exportaciones desalineadas y `login.component.html` ausente; no se modificó ni ocultó. |
| Recursos externos | Correcto para tipografía/build | Roboto ya no se carga; la compilación de producción no depende de Google Fonts. Material Icons externo persiste sólo como deuda de iconografía de runtime. |

## 6. Problemas heredados y riesgos

1. Los specs heredados incluyen referencias como `authInterceptor`, `IdleServiceService`, `LasRoutesService`, `CargeOficiosComponent` y `LecturaAutomaticaOficiosService` que no coinciden con sus exports actuales; además falta la plantilla del login legacy. Son ajenos al shell 2B.
2. El navegador Chrome del entorno no puede iniciar por la combinación de proceso GPU y bloqueo de caché temporal. Impide ejecutar tests y una prueba visual empírica, aunque la compilación TypeScript de los specs es correcta.
3. Existe una advertencia de presupuesto de bundle de producción preexistente. No se modificaron presupuestos ni dependencias para ocultarla.
4. Material Icons sigue siendo un recurso externo de runtime. Se debe planificar iconografía local antes de un requisito offline/PWA estricto.

### Addendum: diagnóstico del runner Chrome/Karma

Se revisaron el target `test-shell`, `karma.shell.conf.cjs`, las versiones instaladas y el launcher de `karma-chrome-launcher` para Windows.

| Elemento | Resultado comprobado |
|---|---|
| Angular CLI / Core | `19.2.19` / `19.2.18` |
| Karma / Chrome launcher | `6.4.4` / `3.2.0` |
| Google Chrome | `158.0.8127.37` en `C:\Program Files\Google\Chrome\Application\chrome.exe` |
| Error original | `GPU process isn't usable` con código `-1073741790` (`0xC0000022`, acceso denegado) y bloqueo de `GPUPersistentCache` dentro de perfiles temporales de Karma. |
| Diagnóstico directo | Chrome headless con perfil propio finaliza con código `21`; Edge 158 tampoco completa en headless. |
| Launcher aplicado | Perfil bajo `.angular/karma-shell-chrome`, GPU/composición/sandbox deshabilitados, renderizado SwiftShader/ANGLE, cachés GPU deshabilitadas y puerto de depuración efímero. |
| Resultado final | Chrome llega a crearse, pero no se conecta a Karma antes de que el servidor finalice; no se ejecuta ningún spec. |

La evidencia descarta un error de TypeScript, rutas, componentes o expectativas de las cinco pruebas. El siguiente intento debe hacerse en un agente Windows con Chromium funcional y sin la restricción local de permisos sobre proceso GPU/caché, o con un navegador aprobado y soportado por un launcher Karma disponible. No se desactivaron tests ni se cambiaron expectativas.

## 7. Seguridad y límites preservados

No se introdujeron login, registro, MFA, JWT, refresh, logout, guards, interceptores de autenticación, llamadas HTTP, Gateway, `ms-auth`, token storage, IndexedDB, Service Worker ni sincronización.

Una búsqueda en los componentes nuevos del shell no encontró `/v1/auth`, `localStorage`, `sessionStorage`, `indexedDB`, `Authorization` ni `HttpClient`. La Fase 3 debe conservar la comunicación exclusiva Angular → Gateway → `ms-auth`, tokens sólo en memoria y reautenticación tras recarga.

## 8. Estado final y recomendación para Fase 3

**Estado: BLOQUEADA para cierre formal de Fase 2B.2.**

Está listo para Fase 3:

- Shell público/privado lazy, rutas y componentes visuales estables.
- Build de producción independiente de la descarga de Roboto/Google Fonts.
- Pruebas específicas del shell escritas, aisladas y compilables.
- Fronteras de seguridad y arquitectura de fase 2A preservadas.

Falta antes de declarar esta fase cerrada:

1. Ejecutar `npx ng run angular-login:test-shell --watch=false --progress=false` en un agente/equipo con Chrome funcional y registrar el resultado.
2. Realizar revisión visual manual a 360, 390, 768, 1024 y 1440 px en un navegador disponible.
3. Mantener separada la reparación de specs legacy; no es requisito para iniciar la integración de Fase 3 si el target de shell pasa en un entorno sano.

No debe iniciarse la implementación de autenticación hasta contar con la autorización expresa para Fase 3 y resolver sus dependencias arquitectónicas documentadas en Fase 2A.3.
