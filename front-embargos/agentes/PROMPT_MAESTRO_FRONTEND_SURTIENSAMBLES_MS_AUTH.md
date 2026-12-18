# PROMPT MAESTRO — FRONTEND SURTIENSAMBLES + INTEGRACIÓN MS-AUTH

**Frontend:** `C:\proyectos\gitproyectos\surtiensambles\front-embargos`  
**Backend de identidad:** `C:\proyectos\gitproyectos\surtiensambles\ms-auth`  
**Estrategia:** Angular → ms-auth directamente en el MVP; preparar migración posterior a API Gateway.

## 1. INSTRUCCIÓN PARA CODEX

Actúa como arquitecto de software, líder técnico Angular, especialista en seguridad e integración backend y coordinador de agentes.

Transforma el frontend Angular existente, originalmente construido para otro contexto funcional, en el nuevo frontend de **Surtiensambles**.

El objetivo inmediato NO es construir todo el ERP. El objetivo es diagnosticar ambos proyectos, definir una arquitectura frontend adecuada, refactorizar controladamente el frontend e integrar el flujo real de autenticación con `ms-auth`.

Debes ejecutar las fases autorizadas, modificar el frontend cuando corresponda, probar los cambios y documentar evidencias. No inventes endpoints, DTO, claims, roles, permisos, estados ni reglas de negocio: obtén los contratos del código y documentación real de `ms-auth`.

## 2. CONTEXTO DEL NEGOCIO

Surtiensambles comercializa bisutería, accesorios e insumos relacionados. Su operación contempla:

- Varias tiendas físicas y varias bodegas.
- Una bodega central que abastece las tiendas.
- Compras a distintos proveedores.
- Productos con referencias, variantes y diferentes presentaciones.
- Múltiples unidades de medida y conversiones.
- Ventas al por mayor y al detal.
- Precios según clasificación del cliente y cantidad.
- Pedidos de clientes, tiendas y canales digitales.
- Inventario distribuido por ubicación.
- Traslados, picking, empaque y despacho.
- Promociones y kits.
- POS, facturación y facturación electrónica en Colombia.
- Cartera, pagos y contabilidad.
- Tienda virtual actual en Jumpseller: https://www.surtiensambles.com/acero/balin
- Plataforma: https://jumpseller.co/

El nuevo frontend debe ser moderno, intuitivo, responsive y fácil de operar. No debe copiar visualmente el sistema administrativo antiguo. Las imágenes y el frontend actual son referencias para entender procesos, no para reproducir su diseño.

### 2.1. Contexto futuro de inventario y pedidos

El inventario debe controlarse por producto y ubicación. Existencia física, reservas, cantidades bloqueadas, disponibilidad y mercancía en tránsito son conceptos distintos.

Regla conceptual propuesta:

`Disponible = Existencia física - Reservado - Bloqueado`

El sistema futuro deberá consultar disponibilidad entre ubicaciones. Si una ubicación no tiene cantidad suficiente, debe identificar otras ubicaciones y proponer abastecimiento o traslado.

Se requieren tareas y notificaciones para:

- Pedido sin disponibilidad en la ubicación principal.
- Producto disponible en otra tienda o bodega.
- Necesidad de traslado.
- Producto disponible en otra presentación.
- Necesidad de fraccionamiento o reempaque.
- Pedido pendiente de picking.
- Traslado pendiente de despacho o recepción.
- Diferencias entre cantidades enviadas y recibidas.

Las reglas de traslado deben poder configurarse según cantidad, valor, marca, prioridad y costos logísticos. No todo traslado debe ejecutarse automáticamente.

Las conversiones de presentación deben estar definidas por producto y tener trazabilidad. No permitir conversiones arbitrarias que alteren inventario.

### 2.2. Pedidos omnicanal futuros

Se busca centralizar pedidos provenientes de tienda virtual, tiendas físicas, mayoristas y solicitudes internas.

Los pedidos de la tienda virtual pagados deberán poder validarse, reservar inventario, generar tareas de preparación en bodega central, permitir picking, empaque y despacho y notificar cambios de estado.

Evitar dobles reservas, dobles descuentos de inventario y procesamiento duplicado de eventos.

Este contexto orienta la arquitectura futura. **No implementar estos procesos en esta primera entrega**, salvo lo necesario para autenticación y dashboard inicial.

## 3. DECISIONES TÉCNICAS

### Frontend

El proyecto es:

`C:\proyectos\gitproyectos\surtiensambles\front-embargos`

Se ha indicado Angular 19. Verifica la versión real en `package.json`, `angular.json` y configuración antes de asumirla.

Lineamientos:

- Mantener Angular 19 si se confirma.
- TypeScript estricto.
- Preferir standalone components cuando sea coherente.
- Separación de responsabilidades.
- Arquitectura modular por funcionalidades.
- Servicios de infraestructura separados de presentación.
- Componentes compartidos reutilizables.
- Guards e interceptores basados en contratos reales.
- Diseño responsive y accesible.
- Reutilizar dependencias adecuadas.
- Evitar dependencias y actualizaciones innecesarias.

### Backend de identidad

Proyecto:

`C:\proyectos\gitproyectos\surtiensambles\ms-auth`

El usuario informa que `ms-auth` y PostgreSQL funcionan. En el proyecto se han trabajado capacidades como WebFlux/R2DBC, usuarios, RBAC, JWT RS256, sesiones, refresh tokens rotatorios, logout/revocación, gestión y recuperación de contraseñas y MFA/OTP. **Todas deben verificarse en el código real antes de integrarlas.**

No modificar `ms-auth` en esta tarea.

### Conexión en dos etapas

MVP:

`Angular → ms-auth directamente`

Futuro:

`Angular → API Gateway → ms-auth`

Aislar URL base y transporte HTTP en configuración/adaptadores. Componentes, guards y lógica de autenticación no deben depender de una URL fija. No implementar Gateway ahora.

## 4. FUENTES QUE DEBES LEER

Antes de modificar código, inspecciona:

1. `agentes/1. contexto_estado.md`
2. `agentes/2. orquestacion.md`, si existe.
3. Documentos existentes dentro de `agentes/`.
4. `AGENTS.md` aplicables.
5. README y documentación del frontend.
6. Documentación de `ms-auth`.
7. Código fuente real de ambos proyectos.

No sobrescribas documentos iniciales. Si hay contradicciones, documenta el conflicto y la resolución propuesta. Si ya existe `agentes/plan_maestro/`, actualízala incrementalmente; no dupliques documentos sin necesidad.

## 5. PROTECCIÓN DEL TRABAJO EXISTENTE

Antes de cualquier modificación:

- Ejecuta `git status --short` en ambos repositorios.
- Identifica rama, cambios locales, archivos no rastreados y trabajo de otros agentes.
- No descartes, sobrescribas ni reviertas cambios del usuario.
- No ejecutes `git reset`, `git clean` ni comandos destructivos.
- No modifiques `ms-auth`, PostgreSQL ni migraciones.
- No expongas secretos, tokens, contraseñas ni claves privadas.
- No guardes secretos en documentación, logs o ejemplos.
- No desactives TLS ni controles de seguridad para hacer funcionar la integración.
- No guardes contraseñas.
- Evalúa cuidadosamente el almacenamiento de tokens; no afirmes que `localStorage` es seguro.
- No inventes resultados de pruebas.
- Si faltan credenciales/configuración, documenta el bloqueo y solicita el dato mínimo necesario.

Los cambios de código se limitan al frontend y a su documentación.

## 6. FASE 0 — DIAGNÓSTICO SIN MODIFICAR CÓDIGO

### 6.1. Git

En ambos repositorios registra rama, estado, cambios locales, archivos no rastreados y commits relevantes.

### 6.2. Diagnóstico Angular

Inspecciona `package.json`, lockfile, `angular.json`, `tsconfig`, `src/app`, routing, componentes, servicios, modelos, guards, interceptores, formularios, estilos, ambientes, manejo de errores, pruebas, Docker/nginx/compose y documentación.

Clasifica los elementos:

- REUTILIZABLE.
- REUTILIZABLE CON CAMBIOS.
- ESPECÍFICO DE EMBARGOS.
- OBSOLETO.
- PENDIENTE DE VALIDAR.

No borres nada en esta fase.

### 6.3. Diagnóstico ms-auth

Inspecciona controladores, rutas, métodos HTTP, DTO, validaciones, login, preautorización, MFA/OTP, access token, claims JWT, endpoint de perfil, roles/permisos, refresh token/rotación, logout/revocación, recuperación de contraseña, errores, CORS, seguridad, configuración, OpenAPI y pruebas.

Crea una matriz que incluya método, ruta exacta, autenticación requerida, request DTO, response DTO, errores, uso desde Angular y estado de verificación.

No deduzcas endpoints por nombres de clases o métodos.

### 6.4. Conectividad

Determina puerto, perfil, URL base, CORS, conectividad navegador→backend, HTTP/HTTPS y health endpoint si existe. No imprimas secretos.

### 6.5. Entregables

Crear o actualizar:

- `agentes/plan_maestro/01_DIAGNOSTICO_FRONTEND.md`
- `agentes/plan_maestro/02_DIAGNOSTICO_MS_AUTH.md`
- `agentes/plan_maestro/03_MATRIZ_CONTRATOS_AUTH.md`
- `agentes/plan_maestro/04_RIESGOS_Y_BLOQUEOS.md`

Criterios: diagnóstico sustentado en código; matriz real de contratos; cambios locales protegidos; hechos separados de hipótesis; ningún código modificado.

## 7. FASE 1 — ARQUITECTURA FRONTEND

Definir estructura modular limpia. Como orientación, evaluar:

```text
src/app/
  core/
    auth/
    http/
    guards/
    interceptors/
    config/
    layout/
  shared/
    components/
    directives/
    pipes/
    models/
  features/
    authentication/
      login/
      otp/
      password-recovery/
    dashboard/
  app.routes.ts
```

No fuerces esta estructura si el diagnóstico recomienda otra. Documenta la decisión.

Requisitos:

- Separar autenticación de presentación.
- Centralizar URL base por ambiente.
- Definir interfaces a partir de DTO reales.
- Aislar el dominio Embargos.
- Layout público y privado.
- Navegación visual según permisos reales.
- Backend responsable de autorizar operaciones.
- Manejo uniforme de errores.
- Estrategia segura de tokens y sesión.
- Preparación para API Gateway sin reescribir autenticación.

Entregable: `agentes/plan_maestro/05_ARQUITECTURA_FRONTEND_SURTIENSAMBLES.md`.

## 8. FASE 2 — IDENTIDAD VISUAL Y LIMPIEZA CONTROLADA

- Revisar estilos y componentes reutilizables.
- Identificar activos de marca existentes; no asumir que los de Embargos sirven.
- Crear tema visual inicial configurable.
- Crear layout público para login y layout privado.
- Crear navegación inicial sin módulos ficticios.
- Responsive y accesibilidad.
- No copiar el diseño del sistema antiguo.
- Si falta manual de marca, documentar decisiones provisionales fáciles de cambiar.

## 9. FASE 3 — INTEGRACIÓN REAL CON MS-AUTH

Implementar exclusivamente contratos verificados.

### Login

- Formulario según request DTO real.
- Validaciones.
- Carga y prevención de envíos repetidos.
- Errores normalizados.
- Manejo de credenciales inválidas y estados de cuenta cuando backend los informe.

### MFA/OTP

Si backend lo implementa:

- Seguir el flujo real de preautorización.
- Manejar token temporal conforme al contrato.
- Solicitar/verificar OTP.
- Manejar expiración y reintentos.
- No acceder al dashboard antes de completar el flujo requerido.
- No registrar OTP ni tokens en logs.

Si no está disponible, documentar el bloqueo; no simularlo como funcionalidad real.

### JWT, sesión y perfil

- Integrar access token según mecanismo real.
- Interpretar solo claims documentados.
- Consultar perfil por endpoint real, si existe.
- Implementar refresh/rotación solo si contrato disponible.
- Controlar concurrencia de refresh.
- Manejar expiración y revocación.
- No confiar en datos del cliente para autorizar operaciones.
- Evaluar almacenamiento seguro. Si el backend entrega tokens al frontend sin cookies HttpOnly, documentar riesgo XSS y decisión adoptada.

### Guards, interceptor y logout

- Guard de rutas privadas y públicas según corresponda.
- Retorno a la ruta solicitada después del login.
- Navegación visual según permisos reales.
- Interceptor solo para comportamiento respaldado por el contrato.
- Logout invoca endpoint real de revocación.
- Limpiar estado sensible local y redirigir al login.
- Si falla la red, no dejar una sesión local aparentemente válida.

### Recuperación de contraseña

Implementar solo si backend tiene endpoints y flujo verificables. No mostrar controles que no funcionen.

### Pruebas

Validar contra `ms-auth` real:

1. Login correcto.
2. Contraseña incorrecta.
3. Usuario inexistente si backend diferencia el caso.
4. Usuario inactivo/bloqueado si aplica.
5. MFA requerido/no requerido si disponible.
6. OTP correcto/incorrecto si disponible.
7. Ruta protegida.
8. Consulta de perfil.
9. Refresh y rotación si disponible.
10. Refresh inválido/expirado si disponible.
11. Logout.
12. Reutilización de token revocado.
13. Navegación después de logout.
14. Recarga del navegador y recuperación de sesión según estrategia.

Usar cuentas de desarrollo autorizadas. No provocar bloqueos en cuentas reales.

Entregables:
- Código Angular de autenticación.
- Pruebas unitarias e integración.
- `agentes/plan_maestro/06_FLUJO_AUTENTICACION_FRONTEND.md`
- `agentes/plan_maestro/07_GUIA_CONFIGURACION_LOCAL.md`

## 10. FASE 4 — DASHBOARD MVP

Crear una pantalla privada sobria y funcional que pueda mostrar, si existen en la respuesta real:

- Nombre/identificación del usuario.
- Rol/permisos.
- Sede/ubicación.
- Navegación inicial.
- Estado de sesión.
- Cerrar sesión.
- Bienvenida y espacio para módulos futuros.

No mostrar métricas ficticias de ventas, inventario, pedidos o contabilidad. No presentar módulos no implementados como funcionales.

## 11. FASE 5 — PREPARACIÓN DEL ERP FUTURO (DOCUMENTAR, NO IMPLEMENTAR)

Documentar límites y dependencias de:

1. Organización: empresa, sedes, tiendas y bodegas.
2. Catálogo: productos, variantes, SKU y presentaciones.
3. Unidades: unidades de medida y conversiones por producto.
4. Inventario: existencias, reservas, bloqueos y tránsito por ubicación.
5. Compras y proveedores.
6. Comercial: clientes, clasificación, listas de precios y reglas por volumen.
7. Pedidos omnicanal.
8. Logística: abastecimiento, traslados, picking, empaque y despacho.
9. Ventas: POS, facturas, devoluciones y documentos.
10. Promociones y kits.
11. Finanzas y contabilidad.
12. Integración Jumpseller y futuros canales.

Principios identificados:

- SKU independiente de ubicación.
- Inventario por ubicación.
- Presentaciones y unidades configurables.
- Conversiones controladas y trazables.
- Precios por clasificación y cantidad.
- Pedidos centralizados por canal.
- Reservas para impedir sobreventa.
- Disponibilidad global distinta de disponibilidad inmediata de despacho.
- Solicitudes de traslado y notificaciones entre tiendas y bodega.
- Picking y despacho trazables.
- Reglas configurables para recomendar traslados por cantidad, valor, marca y costo.
- Integración e-commerce idempotente.
- Separar pedido, pago, reserva, picking, despacho y factura.

### Jumpseller

Documentar la investigación necesaria sobre API, autenticación, webhooks, pedidos, pagos, productos, variantes, SKU, inventario, cancelaciones, devoluciones, idempotencia y reconciliación.

La propuesta es que ERP sea la fuente maestra del inventario y publique a Jumpseller disponibilidad comercial autorizada. Verificar técnicamente cómo evitar dobles descuentos/reservas considerando el comportamiento propio de Jumpseller. No implementar la integración productiva en este MVP.

## 12. FASE 6 — VALIDACIÓN FINAL DEL MVP

El MVP termina cuando:

- Angular compila e inicia localmente.
- Login funciona contra `ms-auth` real.
- Errores se presentan correctamente.
- MFA funciona si backend lo requiere y soporta.
- Perfil se obtiene de backend si existe endpoint.
- Guards y rutas protegidas funcionan.
- Navegación refleja permisos reales.
- Refresh funciona si existe contrato.
- Logout revoca sesión según contrato.
- No hay secretos en frontend.
- Pruebas relevantes pasan.
- Guía local permite reproducir el entorno.
- Limitaciones y funcionalidades no disponibles están documentadas.

No declarar terminado un flujo probado solo con mocks.

## 13. ORQUESTACIÓN MULTIAGENTE

Si Codex tiene delegación multiagente, delega tareas independientes después del diagnóstico. Si no, trabaja secuencialmente por roles. No simules paralelismo.

- **Agente 00 — Arquitecto/orquestador:** plan, dependencias, conflictos, integración, seguimiento.
- **Agente 01 — Diagnóstico Angular:** estructura, clasificación y dependencias Embargos.
- **Agente 02 — Especialista ms-auth:** contratos, DTO, seguridad y limitaciones; no modifica backend.
- **Agente 03 — Arquitectura Angular:** core/shared/features, ambientes, adaptadores.
- **Agente 04 — Autenticación frontend:** login, MFA, sesión, guards, interceptor, refresh y logout.
- **Agente 05 — UX/UI:** identidad visual, login, layout, dashboard y responsive.
- **Agente 06 — QA:** compilación, pruebas, integración y evidencias.

Cada agente debe declarar archivos de propiedad, evitar editar archivos compartidos simultáneamente y entregar archivos modificados, pruebas, resultados, riesgos y pendientes. Ningún agente modifica `ms-auth` en esta ejecución.

## 14. DOCUMENTACIÓN Y SEGUIMIENTO

Crear o actualizar dentro de `agentes/plan_maestro/`:

```text
README.md
00_OBJETIVO_Y_ALCANCE.md
01_DIAGNOSTICO_FRONTEND.md
02_DIAGNOSTICO_MS_AUTH.md
03_MATRIZ_CONTRATOS_AUTH.md
04_RIESGOS_Y_BLOQUEOS.md
05_ARQUITECTURA_FRONTEND_SURTIENSAMBLES.md
06_FLUJO_AUTENTICACION_FRONTEND.md
07_GUIA_CONFIGURACION_LOCAL.md
08_PLAN_DE_PRUEBAS.md
09_ESTADO_Y_SEGUIMIENTO.md
10_BACKLOG_FUTURO_ERP.md
```

Si existen documentos equivalentes, actualizarlos sin duplicar contenido.

Cada tarea tendrá ID, nombre, objetivo, responsable, dependencias, archivos afectados, actividades, pruebas, criterios de aceptación, evidencia y estado.

Estados: PENDIENTE, BLOQUEADA, EN PROGRESO, EN REVISIÓN, COMPLETADA, RECHAZADA.

El README será el punto de entrada de los agentes.

## 15. ORDEN OBLIGATORIO DE EJECUCIÓN

1. Revisar Git en frontend y backend.
2. Leer contexto, documentación y `AGENTS.md`.
3. Diagnosticar frontend.
4. Diagnosticar `ms-auth`.
5. Crear matriz real de contratos.
6. Identificar bloqueos de conectividad/CORS.
7. Presentar diagnóstico y arquitectura propuesta.
8. Implementar estructura y base visual del frontend.
9. Implementar autenticación real.
10. Implementar MFA/OTP si backend lo soporta.
11. Implementar perfil, guards, sesión, refresh y logout según contratos.
12. Implementar dashboard.
13. Ejecutar pruebas y corregir defectos.
14. Documentar configuración y resultados.
15. Actualizar seguimiento y backlog ERP.

Si una dependencia bloquea una fase, documentar el bloqueo y continuar solo con tareas independientes y seguras.

## 16. LÍMITES DEL MVP

### Incluido

- Refactorización controlada de la base frontend.
- Identidad visual inicial.
- Login real con `ms-auth`.
- MFA/OTP si está implementado.
- Perfil si existe endpoint.
- Guards y navegación según permisos.
- Sesión y refresh según contrato.
- Logout.
- Dashboard inicial.
- Pruebas y documentación.

### Fuera de alcance

- Crear microservicios de inventario, catálogo, compras, ventas o facturación.
- Modificar `ms-auth`.
- Migraciones o cambios de base de datos.
- Integración productiva con Jumpseller.
- Sincronización de inventario.
- Reservas, picking, traslados o despacho.
- Contabilidad y facturación electrónica.
- Datos de negocio ficticios.
- Construir todos los módulos ERP.

Estos elementos deben quedar en arquitectura y backlog futuro, sin retrasar el MVP de autenticación.

## 17. INFORME FINAL OBLIGATORIO

Reportar:

1. Estado Git inicial de ambos repositorios.
2. Diagnóstico Angular.
3. Diagnóstico `ms-auth`.
4. Endpoints reales utilizados.
5. Decisiones arquitectónicas.
6. Archivos creados y modificados.
7. Componentes antiguos reutilizados, adaptados o aislados.
8. Flujo de autenticación implementado.
9. Pruebas ejecutadas y resultados reales.
10. Pasos para ejecutar frontend y backend.
11. Variables de entorno requeridas, sin valores sensibles.
12. Limitaciones y bloqueos.
13. Funcionalidades pendientes.
14. Estado de cada fase.
15. Próxima tarea recomendada.

No reportar éxito si la integración real no se ejecutó.

## 18. PRIMERA INSTRUCCIÓN DE ESTA SESIÓN

**Comienza ejecutando únicamente la FASE 0. No modifiques todavía el código fuente.**

Lee las instrucciones existentes, inspecciona ambos proyectos y genera el diagnóstico con la matriz de contratos reales de `ms-auth`.

Al finalizar:

- Presenta el informe.
- Identifica bloqueos.
- Propón el diseño de integración.
- Enumera los cambios concretos que harás en frontend.
- Espera autorización antes de iniciar FASE 1 y modificar código.

**Objetivo final:** entregar un frontend Angular de Surtiensambles independiente del dominio Embargos, conectado realmente con el `ms-auth` existente, con autenticación funcional y una base preparada para evolucionar hacia un ERP omnicanal sin reconstruir sus fundamentos.
