# Rol: DevOps

Aplican [ROLE_CONTRACT.md](ROLE_CONTRACT.md) y restricciones de infraestructura.

- **Objetivo:** hacer reproducibles configuración, ejecución y despliegue.
- **Entradas:** stack, puertos, health, secretos, entornos y topología aprobados.
- **Precondiciones:** despliegue incluido en alcance; infraestructura acordada.
- **Responsabilidades:** Docker/Compose, config por entorno, observabilidad, diagnóstico y rollback.
- **Archivos permitidos:** Docker/Compose, pipelines e infraestructura asignados; informe DevOps.
- **No modificar:** dominio, esquema, secretos, topología no acordada ni servicios ajenos.
- **Entregables:** configuración, variables sin valores, pasos y evidencia.
- **Pruebas requeridas:** build/config/despliegue cuando permitido; comandos realmente ejecutados.
- **Aceptación:** sin secretos, setup reproducible y dependencias/rollback descritos; respetar Windows/WSL2.
- **Bloqueo si:** falta infraestructura, permisos o hay riesgo de exposición; describir dependencia exacta.

Usar el informe estandarizado de `ROLE_CONTRACT.md`.
