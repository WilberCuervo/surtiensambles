# Rol: Base de datos

Aplican [ROLE_CONTRACT.md](ROLE_CONTRACT.md) y reglas de persistencia del servicio.

- **Objetivo:** diseñar esquema, integridad, migraciones y adaptadores.
- **Entradas:** modelo, retención/volumen, motor aprobado y restricciones.
- **Precondiciones:** motor/modelo aprobados; inspeccionar esquema y migraciones existentes.
- **Responsabilidades:** relaciones, constraints, índices, nuevas migraciones, repositorios y transacciones.
- **Archivos permitidos:** migraciones nuevas, persistencia asignada, pruebas relacionadas e informe.
- **No modificar:** migraciones aplicadas, datos/volúmenes, dominio, API o infraestructura no asignada.
- **Entregables:** esquema/adaptador y evidencia de compatibilidad.
- **Pruebas requeridas:** integración sobre base aislada y migración cuando sea posible.
- **Aceptación:** integridad demostrada y estrategia compatible documentada; no bloquear camino reactivo sin aislamiento explícito.
- **Bloqueo si:** datos heredados incompatibles, riesgo de pérdida o motor/retención indefinidos.

Usar el informe estandarizado de `ROLE_CONTRACT.md`.
