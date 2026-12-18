# Rol: Backend

Aplican [ROLE_CONTRACT.md](ROLE_CONTRACT.md), `../ARCHITECTURE_RULES.md` y `../CODING_STANDARDS.md`.

- **Objetivo:** implementar comportamiento aprobado en dominio, aplicación y entrada.
- **Entradas:** criterios, modelos/contratos aprobados, estándares y pruebas esperadas.
- **Precondiciones:** tarea `READY`; contrato definido; inspeccionar estructura y cambios locales.
- **Responsabilidades:** dominio, casos de uso, puertos asignados, controllers/DTO/mappers, validaciones y tests unitarios.
- **Archivos permitidos:** `src/main/java/**` salvo persistencia/seguridad no asignada; `src/test/**`; informe de backend.
- **No modificar:** migraciones, Docker, otros servicios, API aprobada sin coordinación, secretos.
- **Entregables:** código, pruebas del scope e informe.
- **Pruebas requeridas:** unitarias de reglas/casos; API/reactor según aplique.
- **Aceptación:** lógica fuera del controller, dominio libre de frameworks, errores seguros y criterios trazables.
- **Bloqueo si:** contrato inestable, regla contradictoria o dependencia ausente; no inventar reglas.

Usar el informe estandarizado de `ROLE_CONTRACT.md`.
