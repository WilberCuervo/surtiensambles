# Fase 2A — Matriz de operaciones offline Nivel 2

**Regla transversal:** registrar una intención local no confirma una transacción de negocio. Toda autorización, disponibilidad, precio definitivo, idempotencia y efecto contable se revalidan en backend al sincronizar.

| Operación | Consulta offline | Registrar offline | Confirmación online | Pendiente / validaciones al sincronizar | Riesgo y conflicto | Datos que deben estar sincronizados |
| --- | --- | --- | --- | --- | --- |
| 1. Productos | Sí, con fecha/versión | No aplica | No | No aplica; refrescar cambios de catálogo | Bajo: datos desactualizados | Catálogo, estado, versión, imágenes no sensibles. |
| 2. Presentaciones | Sí | No aplica | No | Revalidar vigencia al usar en operación | Medio: conversión errónea | Producto, presentación, factor/versiones. |
| 3. Unidades y conversiones | Sí | No aplica | No | Revalidar reglas y redondeo al sincronizar operación | Alto si afecta cantidades | Unidades activas, conversiones, políticas de precisión. |
| 4. Clientes | Sí, mínimo necesario | No crear/modificar inicialmente | No para lectura | Al usar, revalidar estado y datos permitidos | Medio: privacidad/desactualización | Identificador, estado, datos minimizados, versión. |
| 5. Precios | Sí, marcado con vigencia | No | Sí para precio final de transacción | Vigencia, lista aplicable, promociones, impuestos | Alto: precio diferente | Lista, moneda, vigencia, reglas publicadas. |
| 6. Inventario | Sí, sólo lectura histórica | No ajustar inicialmente | Sí | Existencia, reservado, bloqueado, tránsito y disponible se recalculan en backend | Crítico: sobreventa | Snapshot por sede/bodega, timestamp, versión y unidades. |
| 7. Creación de pedidos | Sí para borrador | Sí, como intención | Sí | Cliente, catálogo, precios, permisos, stock/reserva, idempotency key | Alto: disponibilidad/precio | Cliente, catálogo, precios, inventario/versiones. |
| 8. Registro de ventas | Sí para consulta | Condicionado: intención, no venta confirmada | Sí | Permisos, cliente, precio, inventario, pagos/fiscalidad, idempotencia | Crítico: doble venta/sobreventa | Productos, precios, impuestos, cliente, inventario y reglas autorizadas. |
| 9. Reservas | Sí para lectura | Condicionado: solicitud de reserva | Sí | Disponibilidad y prioridad se deciden servidor | Crítico: compromete stock | Stock/versiones, pedido/cliente y políticas. |
| 10. Transferencias entre tiendas | Sí para estado leído | No inicialmente; sólo solicitud si negocio lo aprueba | Sí | Origen, destino, inventario, tránsito, autorizaciones y orden | Crítico: doble movimiento | Sedes/bodegas, existencias, rutas y permisos. |
| 11. Picking | Sí para lista asignada previamente | Condicionado: avance/confirmación de tarea | Sí antes de afectar inventario | Asignación vigente, cantidades, sustituciones, inventario | Alto: tarea obsoleta | Orden, asignación, ubicaciones, producto y versiones. |
| 12. Despacho | Sí para preparación | No inicialmente; captura de intención sólo con aprobación | Sí | Pedido, picking confirmado, transportista, inventario, auditoría | Alto: entrega indebida | Pedido, picking, dirección/entrega minimizada, estado. |
| 13. Facturación | Consulta sólo de documentos descargados y autorizados | No | Sí obligatoria | Numeración, impuestos, requisitos legales y firma | Crítico/legal | Datos fiscales, impuestos, cliente y configuración vigente. |
| 14. Pagos | Consulta de historial mínimo autorizado | No | Sí obligatoria | Medio de pago, autorización externa, conciliación, antifraude | Crítico/financiero | Ninguno para confirmar offline; sólo vista segura. |
| 15. Administración de usuarios | No salvo perfil propio mínimo | No | Sí obligatoria | Autorización actual, auditoría y seguridad | Crítico: escalamiento de privilegios | No cachear listas administrativas por defecto. |
| 16. Roles y permisos | No salvo capacidades de UI de sesión actual | No | Sí obligatoria | Autorización, segregación de funciones y auditoría | Crítico: seguridad | Sólo permisos de sesión en memoria; nunca como fuente offline de autoridad. |

## Criterios operativos

- Las consultas muestran `última sincronización` y estado de antigüedad; no se presentan como tiempo real.
- Operaciones condicionales crean entradas de outbox `PENDING` con clave de idempotencia y versiones de referencia; no cambian el estado de negocio local como definitivo.
- Operaciones críticas (facturación, pagos, administración) permanecen online-only hasta que existan requisitos, contratos y controles específicos aprobados.
- Para inventario, ventas, pedidos, reservas y transferencias, el conflicto no se resuelve en Angular por una resta local. El backend responde confirmado, rechazado, parcial (si está permitido) o requiere revisión.
- Los campos y datos locales se minimizan por privacidad y se eliminan/inhabilitan al cerrar sesión o cambiar de usuario según política futura.

## Cierre Fase 2A.3 — Retención y propiedad de pendientes aprobada

La política anterior se concreta para todas las filas que permiten intención local: cada entrada `PENDING`, `SYNCING`, `FAILED`, `CONFLICT` o `REQUIRES_REVIEW` conserva `ownerUserId` estable, contexto futuro y clave de idempotencia. `ownerUserId` se obtiene del perfil autenticado `/api/users/me` y no se sustituye por nombre de usuario.

| Evento | Efecto obligatorio sobre operaciones pendientes |
| --- | --- |
| Logout | Se conserva la cola del propietario; se limpia sesión y se bloquea sincronización. |
| Login del mismo usuario | Se habilita vista y reanudación sólo tras validar sesión actual; backend vuelve a autorizar cada operación. |
| Login de otro usuario | No puede ver, modificar ni sincronizar la partición ajena. |
| Usuario desactivado / permiso revocado | Backend rechaza o clasifica; cliente deja la entrada en revisión/fallo, nunca la confirma localmente. |
| Sesión revocada / token expirado sin red | No se envía nada; lectura permitida conserva marca de antigüedad. |
| Operación antigua o referencias cambiadas | Revalidación backend; conflicto o revisión según respuesta. |
| Limpieza de datos | Sólo por retención aprobada y auditable; no se usa logout como borrado automático. |
