# Fase 2A — Arquitectura offline-first Nivel 2

**Decisión de alcance aprobada:** Nivel 2 — consultas offline y operaciones pendientes de sincronización.  
**Estado:** arquitectura conceptual; no se implementa IndexedDB, PWA, Service Worker, cifrado ni sincronización en esta fase.

## 1. Alcance y límites

Nivel 2 permite consultar una copia local previamente sincronizada y registrar determinadas **intenciones** de negocio mientras no hay conectividad. La confirmación, autorización, cálculo de disponibilidad, facturación e inventario definitivo pertenecen al backend cuando la operación se sincroniza.

No equivale a una tienda autónoma ni a confirmación local de ventas, pagos o inventario. Nivel 3, si se aprobara, requeriría un modelo distribuido de negocio, contratos y resolución de conflictos más profundos; no se diseña ni implementa ahora.

## 2. Arquitectura conceptual y responsabilidades

```mermaid
flowchart TB
  UI[Angular features] --> R[Repositorio de lectura]
  UI --> O[Servicio de operaciones offline]
  R --> DB[(IndexedDB por usuario)]
  O --> Q[(Outbox persistente)]
  C[Servicio de conectividad] --> S[Orquestador de sincronización]
  Q --> S
  DB --> S
  SW[Service Worker/PWA] -. cache de aplicación y consultas seleccionadas .-> UI
  S -->|HTTPS + idempotency key| GW[Gateway]
  GW --> BE[Microservicio dueño]
  BE --> TX[Validación, idempotencia, transacción y conflicto]
  TX --> S
  S --> DB
  S --> UI
```

| Componente | Responsabilidad | No es responsable de |
| --- | --- | --- |
| Repositorio de lectura | Consultas locales, marca de antigüedad y versión de referencia | Confirmar estado de negocio. |
| Outbox persistente | Guardar intención local y transiciones de sincronización atómicas | Autorizar, deducir stock o emitir factura. |
| Orquestador | Ordenar, reintentar y correlacionar operaciones | Resolver unilateralmente una regla comercial. |
| Service Worker | Disponibilidad de activos y caché HTTP explícitamente permitida | Base de datos de negocio ni cola transaccional. |
| Gateway | Frontera única, autenticación y ruteo | Decidir conflicto de inventario. |
| Backend propietario | Idempotencia, autorización y transacción de negocio | Confiar en disponibilidad calculada en cliente. |

## 3. Persistencia local: IndexedDB y alternativas

| Opción | Evaluación |
| --- | --- |
| IndexedDB nativo | API estándar, transacciones y almacenamiento de objetos indexados; exige manejar eventos, versión y errores de bajo nivel. Adecuado si se quiere cero dependencia y una capa propia pequeña. |
| Dexie | Envoltura de IndexedDB con esquema declarativo, transacciones y migraciones más legibles. Recomendada para evaluar en una fase futura si la cola y consultas crecen; no se instala ahora. |
| Cache API | Correcta para pares request/response HTTP y activos; no para datos transaccionales, relaciones ni outbox. |
| Web Storage | Insuficiente para datos de negocio y no apto para tokens; se descarta. |

IndexedDB persiste normalmente tras cerrar navegador, pero está sujeto a cuota, limpieza del usuario, navegación privada y políticas de navegador. Se debe consultar `navigator.storage.estimate()`, capturar `QuotaExceededError`, limitar la retención y permitir limpieza por usuario. Los datos son por origen: una misma instalación debe particionarse por usuario y futura organización/sede.

Un diseño futuro puede usar stores separados: `metadata`, `reference-data`, `read-models`, `outbox`, `sync-results` y `audit-local`. Toda escritura de una intención y su estado inicial deberá ocurrir en una transacción IndexedDB. Las migraciones se versionan; si una migración falla, no se debe dejar un esquema parcial y la aplicación debe informar recuperación/limpieza controlada.

## 4. PWA y Service Worker

Angular Service Worker es útil para cachear el shell estático y, con políticas muy acotadas, respuestas HTTP de sólo lectura. No debe usarse como base de datos de negocio ni como garantía de que una escritura se reenviará. Sus `dataGroups` cachean respuestas HTTP bajo políticas de edad/estrategia, no resuelven modelo local, conflictos ni outbox.

La sincronización primaria debe ejecutarse al abrir la app, tras un intento real exitoso de conectividad y mientras la aplicación está activa. `navigator.onLine` y eventos `online/offline` son señales, no prueba de que Gateway o el servicio dueño estén disponibles. Background Sync puede usarse en el futuro como optimización opcional: tiene soporte limitado, exige contexto seguro y el navegador puede limitar o no ejecutar reintentos. No puede ser requisito de corrección.

## 5. Cola persistente de operaciones

Cada elemento del outbox debe ser inmutable en su intención y tener, como mínimo:

| Campo | Propósito |
| --- | --- |
| `operationId` | UUID cliente para correlación/auditoría. |
| `idempotencyKey` | Clave estable enviada al backend; nunca cambia en reintentos. |
| `type` | Tipo versionado de operación, no URL heredada. |
| `entityId` | Entidad objetivo cuando exista. |
| `payload` | Datos mínimos, validados localmente; sin credenciales ni tokens. |
| `userId` / contexto | Dueño de la intención y partición de datos; futura organización/sede. |
| `deviceId` | Identificador de instalación no secreto y rotatable. |
| `createdAtLocal`, `lastAttemptAt`, `attemptCount` | Auditoría y backoff. |
| `referenceVersion` | Versión/fecha de datos base que el usuario vio. |
| `state` | Estado de la máquina abajo. |
| `serverResult`, `error` | Resumen sanitizado, código/correlación; sin tokens. |

### 5.1 Máquina de estados

```mermaid
stateDiagram-v2
  [*] --> PENDING: intención local validada
  PENDING --> SYNCING: sesión válida + conectividad comprobada
  SYNCING --> SYNCED: respuesta idempotente confirmada
  SYNCING --> PENDING: fallo transitorio/red
  SYNCING --> FAILED: rechazo no recuperable
  SYNCING --> CONFLICT: versión/disponibilidad incompatible
  CONFLICT --> REQUIRES_REVIEW: no hay resolución automática aprobada
  CONFLICT --> PENDING: usuario/backend prepara nueva intención
  FAILED --> REQUIRES_REVIEW: requiere corrección humana
  PENDING --> REQUIRES_REVIEW: sesión/cambio de usuario/política bloquea envío
```

`SYNCING` debe tener recuperación ante cierre o reinicio: al iniciar, una operación abandonada se reconcilia consultando su `idempotencyKey` o se vuelve `PENDING` de forma segura. No debe reenviarse ciegamente.

## 6. Flujo de sincronización

```mermaid
sequenceDiagram
  participant U as Usuario
  participant A as Angular/Outbox
  participant G as Gateway
  participant B as Backend dueño
  U->>A: registra intención sin conectividad
  A->>A: transacción IndexedDB: PENDING + idempotencyKey
  Note over A: no confirma negocio
  A->>G: al recuperar conectividad, enviar operación
  G->>B: Bearer + clave de idempotencia
  B->>B: autorizar, deduplicar, validar versión/reglas
  alt aceptada
    B-->>A: resultado confirmado
    A->>A: SYNCED y actualización local
  else conflicto/rechazo
    B-->>A: código, estado y correlación
    A->>A: CONFLICT/FAILED/REQUIRES_REVIEW
  else respuesta perdida
    A->>G: consultar/reintentar con misma idempotencyKey
    B-->>A: mismo resultado idempotente
  end
```

Reglas propuestas: ordenar por dependencias explícitas; bloquear operaciones posteriores que dependan de una anterior no confirmada; aplicar backoff exponencial con límite y jitter; no sincronizar sin sesión válida; reintentar sólo fallos clasificados como transitorios; conservar la misma `idempotencyKey`; aceptar resultados parciales por operación, no como éxito del lote completo.

No existen endpoints de sincronización ni contrato de idempotencia inspeccionados para los futuros microservicios ERP. Es una propuesta de contrato futuro que deberá pertenecer al servicio dueño y ser versionada antes de implementar cliente.

## 7. Conflictos de inventario y disponibilidad

Los conceptos se mantienen separados: existencia física, cantidad reservada, bloqueada, en tránsito y disponible. Sólo el backend calculará disponibilidad y decidirá reservas/deducciones conforme a reglas de negocio aprobadas.

Escenario: ambas tiendas poseen una consulta local de 10 unidades; sin red, A registra intención de venta por 8 y B por 7. Cuando sincronizan, el backend procesa transaccionalmente en un orden. Si A confirma 8 y no hay otras reglas, B no puede presumir que 7 sean confirmables. La respuesta de B debe declarar conflicto/rechazo o un resultado parcial únicamente si una regla comercial explícita lo permite.

Alternativas que requieren decisión de negocio: rechazar la segunda intención, aceptar cantidad parcial, requerir revisión humana, generar alerta, o aplicar reglas de prioridad/reserva. El cliente debe mostrar intención pendiente y resultado final, sin afirmar venta confirmada antes de la respuesta del backend.

## 8. Sesión y seguridad offline

- Offline no equivale a autenticado en línea. Una autorización local temporal sólo permite el subconjunto aprobado y no reemplaza validación backend.
- No guardar contraseñas, OTP, access/refresh token ni claves criptográficas en IndexedDB.
- Si expira la sesión mientras no hay red, bloquear sincronización y acciones sensibles; las lecturas locales permitidas se marcan como potencialmente desactualizadas.
- Logout, expiración irrecuperable o cambio de usuario deben impedir que el nuevo usuario vea datos privados previos y aplicar la política de borrado/retención aprobada.
- El cifrado local puede reducir exposición física, pero no elimina XSS si la aplicación activa puede descifrar. No se adopta mecanismo de cifrado hasta definir amenazas, claves y recuperación.
- Un dispositivo perdido/robado, perfil de navegador compartido o borrado de almacenamiento deben considerarse fallos esperables; IndexedDB no es respaldo definitivo.

## 9. Escenarios de fallo y control esperado

| Escenario | Comportamiento esperado |
| --- | --- |
| Red cae al registrar | Transacción local completa o error visible; si queda `PENDING`, no se confirma negocio. |
| Navegador se cierra con pendientes / equipo reinicia | Outbox persiste; al volver se reconcilia `SYNCING` incompleto por idempotency key. |
| Red regresa horas o días después | Verificar sesión, actualizar referencias críticas y sincronizar en orden; conflictos pueden aumentar. |
| Backend rechaza | `FAILED` o `CONFLICT` con mensaje seguro y correlación; no reintentar automáticamente rechazo de negocio. |
| Backend procesa pero respuesta se pierde | Consultar/reintentar con la misma clave; backend devuelve resultado previo, no duplica. |
| Doble sincronización | Idempotencia en backend por usuario/contexto/tipo/clave evita doble efecto. |
| Producto modificado offline | Detectar versión o validar de nuevo; actualizar lectura y pedir revisión si cambia la intención. |
| Cuota agotada | Capturar error, evitar pérdida silenciosa, guiar a liberar/sincronizar; no crear operación sin persistencia confirmada. |
| Logout con pendientes | Detener envío y aplicar política explícita: borrar, conservar cifrado/inhabilitado o exigir revisión del dueño. |
| Otro usuario entra | Aislar stores por usuario y borrar/inutilizar datos previos antes de exponer interfaz. |

## 10. Evolución a Nivel 3 y fuentes técnicas

Nivel 3 requeriría resolución distribuida por dominio, capacidades de operación autónoma, políticas de prioridad y posiblemente sincronización bidireccional/delta. Nivel 2 debe conservar `operationId`, versiones y auditoría para no cerrar esa evolución, pero no anticipar reglas comerciales.

Referencias consultadas: [Angular Service Worker](https://angular.dev/ecosystem/service-workers), [configuración de data groups](https://angular.dev/ecosystem/service-workers/config), [IndexedDB y límites](https://developer.mozilla.org/en-US/docs/Web/API/IndexedDB_API/Basic_Terminology), [cuotas de almacenamiento](https://developer.mozilla.org/en-US/docs/Web/API/Storage_API/Storage_quotas_and_eviction_criteria), [Background Sync](https://developer.mozilla.org/en-US/docs/Web/API/Background_Synchronization_API) y [Dexie/migraciones](https://dexie.org/docs/Tutorial/Understanding-the-basics). Las referencias fundamentan capacidades de plataforma; no definen contratos de negocio de Surtiensambles.

## 11. Cierre Fase 2A.3 — Aislamiento de operaciones pendientes por usuario

La decisión aprobada conserva operaciones pendientes después de logout, pero las hace inaccesibles hasta que se autentique su propietario. El modelo conceptual queda separado así:

| Clase de dato | Ubicación conceptual | Retención / acceso |
| --- | --- | --- |
| Datos de consulta descargados | Stores de lectura, particionados por propietario y contexto futuro | Sólo visibles para el propietario autenticado; llevan versión y fecha. |
| Datos temporales de sesión | Memoria | Se descartan en logout, expiración o recarga. |
| Outbox pendiente | Store persistente por propietario | Se conserva en logout; sólo el propietario puede enumerar, editar o sincronizar. |
| Resultados de sincronización/auditoría local | Store del propietario | Resumen sanitizado, sin token/credencial; sujeto a retención y limpieza controlada. |
| Datos sensibles | No se persisten salvo caso futuro aprobado | No incluir contraseñas, OTP, access/refresh token ni claves. |

### 11.1 Identificador de propietario comprobado

`ms-auth` confirma por inspección que el JWT emite `sub` como identificador numérico de usuario y que `GET /api/users/me` devuelve `UsuarioResponse.id`. Después de un login válido, la Fase 3 deberá obtener `/api/users/me` y guardar en memoria el `id` devuelto; ese `id` estable, no `username` ni correo, será `ownerUserId` de cada operación y partición local. La implementación debe verificar coherencia entre el sujeto autenticado y el perfil recibido antes de abrir datos privados.

### 11.2 Reglas de aislamiento y reanudación

1. Al crear una intención, una transacción local graba `ownerUserId`, contexto organizacional/sede cuando exista, `operationId`, `idempotencyKey` y estado `PENDING`.
2. Logout conserva outbox y resultado local del dueño, elimina la sesión en memoria y bloquea todo envío.
3. Al iniciar sesión, sólo se abre la partición cuyo `ownerUserId` coincide con el perfil actual. Otro usuario no recibe contador, vista ni capacidad de sincronizar operaciones ajenas.
4. La sincronización exige sesión vigente del propietario, Bearer actual y validación backend de permiso, estado de cuenta, reglas y versión de referencia por cada operación.
5. Si la cuenta fue desactivada, perdió permisos, su sesión fue revocada o el backend rechaza la intención, no se elimina silenciosamente: queda `FAILED`, `CONFLICT` o `REQUIRES_REVIEW` según el resultado. Sólo una política de retención aprobada podrá limpiarla posteriormente.
6. Operaciones antiguas deben superar una ventana de antigüedad y revalidación de referencias antes de envío; no se confirma una intención con datos obsoletos sin respuesta backend.
7. En un dispositivo compartido, la UI no mostrará datos de otro usuario; el cierre de sesión bloquea la partición previa y la limpieza controlada puede ejecutarse sólo bajo política explícita, sin destruir evidencia pendiente automáticamente.

No hay endpoint de sincronización ni contrato de idempotencia de módulos ERP inspeccionado. Esta política define controles cliente; el backend deberá incorporar la validación de propietario y la idempotencia en cada contrato futuro.
