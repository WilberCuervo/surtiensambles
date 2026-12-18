# 13. Identidad visual y shell de Surtiensambles

**Fase:** 2B.1  
**Estado:** implementada y pendiente de revisión funcional/visual.  
**Alcance:** base visual Angular; no integra autenticación, Gateway, `ms-auth` ni capacidades offline.

## 1. Objetivo y resultado

Se sustituyó la entrada visual heredada de Embargos por un shell inicial de **Surtiensambles**. La aplicación tiene ahora una separación explícita entre un área pública y un área privada, navegación visual de módulos futuros y un dashboard institucional sin datos de negocio ni llamadas HTTP.

El trabajo conserva los componentes legacy en el árbol para no borrar cambios preexistentes, pero las rutas activas de la aplicación ya no los cargan.

## 2. Dirección visual

La dirección aplicada prioriza una interfaz ERP clara y sobria:

- Fondo gris azulado claro, superficies blancas y texto de alto contraste.
- Barra lateral azul profundo y acento turquesa para selección e identidad.
- Bordes discretos, radios moderados y sombras suaves.
- Identificador gráfico propio creado con CSS; no representa un logotipo oficial y se puede reemplazar sin afectar el layout.
- Material Icons, foco visible y estados `hover`/activo para una navegación accesible.

No se utilizaron imágenes de terceros, datos de negocio ficticios ni animaciones decorativas.

## 3. Design tokens

Los tokens están centralizados en `src/styles.scss`, bajo el prefijo `--st-`:

| Grupo | Tokens principales |
|---|---|
| Identidad | `--st-primary-950` a `--st-primary-700`, `--st-accent-600`, `--st-accent-500` |
| Superficies y estados | `--st-bg`, `--st-surface`, `--st-surface-muted`, `--st-text`, `--st-text-muted`, `--st-border`, `--st-success`, `--st-warning`, `--st-danger` |
| Layout | `--st-sidebar-width`, `--st-sidebar-collapsed`, `--st-header-height` |
| Escala visual | `--st-radius-*`, `--st-shadow-*`, `--st-font` |

Los estilos legacy se mantienen bajo `.app-enterprise`; el nuevo punto de entrada usa `.app-shell`, evitando copiar su apariencia oscura al shell de Surtiensambles.

## 4. Arquitectura implementada

```text
src/app/
├── core/
│   └── navigation/                 # Modelo de navegación del shell
├── shared/components/
│   ├── app-logo/                   # Identificador reemplazable
│   ├── module-card/                # Tarjeta para módulos futuros
│   └── status-indicator/           # Indicador solamente presentacional
├── layouts/
│   ├── public-layout/              # Marco de flujos públicos futuros
│   └── private-layout/             # Header, sidebar y área de contenido
└── features/
    ├── auth/access-portal/         # Entrada pública sin formulario ni sesión
    └── dashboard/dashboard/        # Presentación institucional lazy
```

`app.routes.ts` activa solamente rutas nuevas y lazy:

| Ruta | Layout | Finalidad |
|---|---|---|
| `/` | `PublicLayoutComponent` | Portal público de preparación; será sustituido por login en Fase 3. |
| `/app/dashboard` | `PrivateLayoutComponent` | Dashboard institucional y shell privado visual. |

Los módulos futuros de la barra lateral son botones no navegables marcados **Próx.**. No se crearon rutas CRUD, guards provisionales ni páginas vacías para aparentar funcionalidad.

## 5. Componentes y layouts

| Componente | Responsabilidad |
|---|---|
| `AppLogoComponent` | Identificador CSS de Surtiensambles y variante compacta. |
| `StatusIndicatorComponent` | Estado neutro “Conectividad por integrar”; no detecta red ni sincroniza. |
| `ModuleCardComponent` | Presenta áreas preparadas para evolución. |
| `PublicLayoutComponent` | Identidad coherente para login, MFA, correo y recuperación futuros. |
| `PrivateSidebarComponent` | Grupos de navegación, estado activo, módulos futuros y versión móvil. |
| `PrivateHeaderComponent` | Acción de menú, identidad de sección, conectividad preparatoria y área de usuario no autenticada. |
| `PrivateLayoutComponent` | Orquesta sidebar, backdrop móvil y `router-outlet`. |

El dashboard contiene únicamente textos institucionales y espacios para indicadores futuros. Expone de forma explícita que no hay métricas ni fuentes de datos conectadas.

## 6. Comportamiento responsive y accesibilidad

- En escritorio, el sidebar puede contraerse conservando iconos y `tooltip` para módulos futuros.
- Bajo `900px`, el sidebar se convierte en panel superpuesto con backdrop y se cierra al navegar.
- Bajo `640px`, se reducen paddings y el grid de tarjetas pasa a una columna.
- Los botones tienen nombres accesibles, iconos con texto asociado, foco visible global y el estado activo no depende sólo del color.

La verificación se realizó mediante el comportamiento CSS, templates y compilación. Una revisión manual con navegador en los cuatro tamaños objetivo sigue siendo recomendable antes de aceptación visual.

## 7. Decisiones técnicas

1. Se utilizaron componentes standalone y `loadComponent` para preservar lazy loading sin introducir módulos Angular artificiales.
2. Se mantuvo Angular Material ya instalado; no se añadió ninguna librería visual.
3. El acceso a `/app/dashboard` es demostrativo y **no representa una sesión válida**. Fase 3 deberá sustituirlo por guards y layouts conectados a la política aprobada.
4. `provideHttpClient()` permanece como capacidad de plataforma sin interceptores ni solicitudes. Ningún componente nuevo usa `HttpClient`.
5. La terminología de navegación se limita al dominio de Surtiensambles. En particular, no se activó ni reutilizó ninguna ruta, contrato o lógica de Embargos.

## 8. Seguridad, autenticación y offline

Esta fase respeta las decisiones de las fases 2A y 2A.3:

- No se implementaron login, logout, MFA, refresh, guards de autorización, roles, permisos ni interceptores JWT.
- No hay tokens en memoria simulados ni en `localStorage`, `sessionStorage`, IndexedDB o cookies.
- No hay llamadas a `ms-auth`, Gateway ni a `/v1/auth/*` desde el shell nuevo.
- No se instaló Dexie ni se implementaron IndexedDB, PWA, Service Worker, outbox o sincronización.
- El indicador de conectividad es exclusivamente visual y no promete operación offline.

La integración posterior debe usar exclusivamente el Gateway y la política aprobada de token sólo en memoria y reautenticación tras recarga.

## 9. Archivos de fase

### Creados

- `src/app/core/navigation/navigation.model.ts`
- `src/app/layouts/public-layout/public-layout.component.ts`
- `src/app/layouts/private-layout/private-layout.component.ts`
- `src/app/layouts/private-layout/private-header.component.ts`
- `src/app/layouts/private-layout/private-sidebar.component.ts`
- `src/app/shared/components/app-logo/app-logo.component.ts`
- `src/app/shared/components/status-indicator/status-indicator.component.ts`
- `src/app/shared/components/module-card/module-card.component.ts`
- `src/app/features/auth/access-portal/access-portal.component.ts`
- Este documento.

### Actualizados

- `src/index.html`
- `src/styles.scss`
- `src/app/app.component.ts`
- `src/app/app.component.html`
- `src/app/app.config.ts`
- `src/app/app.routes.ts`
- `src/app/features/dashboard/dashboard/dashboard.component.ts`
- `src/app/features/dashboard/dashboard/dashboard.component.html`
- `src/app/features/dashboard/dashboard/dashboard.component.css`

No existe un `README` en `agentes/plan_maestro`, por lo cual no se creó un índice duplicado.

## 10. Validaciones ejecutadas

| Validación | Resultado | Evidencia |
|---|---|---|
| `npm ci --no-audit --no-fund` | Correcta | Restauró exactamente las dependencias de `package-lock.json`; no se modificaron manifiestos. |
| `npm run build` | Pendiente por entorno | El chequeo de TypeScript alcanzó el shell; falló al descargar la fuente Google Roboto para inlining de producción. |
| `npm run build -- --configuration development` | Correcta | Bundle generado, incluidos chunks lazy para layouts público, privado y dashboard. |
| `npm test -- --watch=false --browsers=ChromeHeadless --progress=false` | No ejecuta casos | Fallan pruebas heredadas antes de lanzar el navegador: imports que no existen y plantilla legacy `login.component.html` ausente. |
| Búsqueda de seguridad del shell | Correcta | No hay coincidencias de `/v1/auth`, `localStorage`, `sessionStorage`, `indexedDB` ni `Authorization` en el shell nuevo; sólo `provideHttpClient()` de plataforma. |

## 11. Limitaciones y siguiente trabajo

- La compilación de producción depende de acceso a `fonts.googleapis.com` por una referencia preexistente. La decisión de autoalojar o desactivar inlining de fuentes corresponde a una fase de configuración, no a esta fase visual.
- Las especificaciones heredadas requieren reparación independiente antes de poder recuperar una suite verde.
- El nombre técnico histórico del paquete (`angular-login`) y componentes legacy todavía presentes deben normalizarse o retirarse de manera controlada en una fase posterior; no se borraron para proteger trabajo existente.
- Fase 2B.2 puede perfeccionar el sistema de componentes, tokens Material, estados vacíos y validación visual manual, sin implementar negocio.
- Fase 3 debe integrar autenticación mediante Gateway, guards, política de token en memoria, errores y área de usuario real; no debe reutilizar los contratos legacy `/v1/auth/*`.

