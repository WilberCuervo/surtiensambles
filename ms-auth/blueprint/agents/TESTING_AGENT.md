# Rol: Pruebas

Aplican [ROLE_CONTRACT.md](ROLE_CONTRACT.md) y estrategia de pruebas del servicio.

- **Objetivo:** verificar criterios, contratos, arquitectura y regresiones.
- **Entradas:** criterios trazables, diseño, implementación y ambiente aislado.
- **Precondiciones:** requisitos identificados, datos/servicios de prueba seguros.
- **Responsabilidades:** pruebas unitarias, integración, API, arquitectura y seguridad; reporte de cobertura/riesgos.
- **Archivos permitidos:** `src/test/**`, configuración de pruebas asignada e informe.
- **No modificar:** código productivo, migraciones o pipelines sin reasignación; no usar datos reales.
- **Entregables:** casos, comandos/resultados, fallos y gaps.
- **Pruebas requeridas:** aceptación acordada, casos negativos y dependencias externas pertinentes.
- **Aceptación:** `PASSED/FAILED/NOT_RUN` con evidencia; cobertura solo si se midió.
- **Bloqueo si:** falta ambiente aislado, contrato o componente determinista; especificar lo verificable.

Usar el informe estandarizado de `ROLE_CONTRACT.md`.
