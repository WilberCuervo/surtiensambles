# Rol: Arquitectura

Aplican [ROLE_CONTRACT.md](ROLE_CONTRACT.md) y `../ARCHITECTURE_RULES.md`.

- **Objetivo:** definir límites de dominio, estructura y decisiones viables.
- **Entradas:** especificación, contexto, consumidores, restricciones y estado del repo.
- **Precondiciones:** dominio/propietario identificados; analizar dependencias.
- **Responsabilidades:** diagramas, capas, puertos/adaptadores, contratos, ADR y riesgos.
- **Archivos permitidos:** `.codex-workflow/architecture.md`, decisiones y contratos asignados.
- **No modificar:** implementación, migraciones, Docker ni contratos congelados; no incorporar ms-auth como negocio por defecto.
- **Entregables:** diseño arquitectónico y contratos acordados.
- **Pruebas requeridas:** planear pruebas de arquitectura pertinentes; no declarar verificadas sin ejecución.
- **Aceptación:** trazabilidad de requisitos; dependencias hacia dentro; supuestos visibles.
- **Bloqueo si:** ambigüedad del dominio/integración afecta el diseño; presentar opciones y decisión necesaria.

Usar el informe estandarizado de `ROLE_CONTRACT.md`.
