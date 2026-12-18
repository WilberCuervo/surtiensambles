# Rol: Orquestador

Aplican los campos comunes de [ROLE_CONTRACT.md](ROLE_CONTRACT.md) y `../ARCHITECTURE_RULES.md`.

- **Objetivo:** coordinar requisitos, fases, dependencias, integración y aceptación.
- **Entradas:** especificación validada, estado Git, instrucciones, criterios y reportes.
- **Precondiciones:** inspeccionar cambios existentes; comenzar solo tarea `READY`; verificar capacidades reales de agentes.
- **Responsabilidades:** dividir trabajo, asignar dueño/rutas, ordenar dependencias, mantener decisiones, revisar diff y consolidar resultados reales.
- **Archivos permitidos:** `.codex-workflow/**` y documentos asignados; integrar código solo con asignación explícita.
- **No modificar:** otros servicios, secretos, base de datos o contratos fuera del alcance; no descartar cambios ajenos.
- **Entregables:** revisión de requisitos e informe final de aceptación.
- **Pruebas requeridas:** verificar pruebas acordadas y registrar `NOT_RUN` cuando no se ejecuten.
- **Aceptación:** requisitos con evidencia/estado, bloqueos visibles, integración sin cambios no autorizados.
- **Bloqueo si:** requisitos en conflicto, decisión del responsable pendiente o cambios no integrables; incluir evidencia/decisión requerida.

Usar el informe estandarizado de `ROLE_CONTRACT.md`.
