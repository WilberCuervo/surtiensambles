# Modelo de estado

Cada ejecución se guarda en `runs/<run-id>/` con `plan.json`, `state.json`, la especificación congelada, handoffs por rol e informes. Los archivos JSON se guardan de forma atómica. Se reanuda usando el mismo `--run-id`; no se sobrescribe un run existente. El sistema asume un único operador escritor.

Estados: `PENDING`, `READY`, `IN_PROGRESS`, `BLOCKED`, `COMPLETED`, `FAILED`. Resultados de validación: `PASSED`, `FAILED`, `NOT_RUN`.

```text
PENDING ── dependencias completadas ──> READY ── start ──> IN_PROGRESS
  └── dependencias incompletas ──> BLOCKED                 ├── complete + entregables + PASSED ──> COMPLETED
                                                            ├── block ──> BLOCKED
                                                            └── fail ──> FAILED
BLOCKED ── unblock (dependencias completas) ──> READY
FAILED ── retry (dependencias completas) ──> READY
```

El runtime valida dependencias y evita iniciar una tarea con dependencias pendientes. Solo una tarea puede estar `IN_PROGRESS` en cada ejecución. `complete` comprueba existencia y ubicación segura de entregables, el alcance de archivos registrado por el handoff y requiere `--validation PASSED`. La validación declarada por quien ejecuta debe corresponder a evidencia real; el runtime no ejecuta automáticamente la aceptación funcional.

Al iniciar una tarea se guarda un snapshot de ruta, tamaño, fecha de modificación y tipo de cada archivo del workspace. Al completar, bloquear o fallar se compara el snapshot y se rechazan cambios fuera de los globs del rol. El runtime no lee contenidos de archivos. Por ello la comprobación detecta altas, bajas y cambios reflejados en metadatos, pero no puede detectar una modificación cuyo tamaño y `mtime` se restauren exactamente. Revisar el diff sigue siendo parte obligatoria del control humano. Symlinks aparecen como cambios y deben respetar también el alcance del rol; las rutas de entregables se resuelven y no pueden escapar del workspace.

Cada transición queda en `events` y actualiza `state.json` y los estados duplicados del plan. `report` presenta cantidades, estados, evidencia, razones de bloqueo, historial de transiciones y validaciones `PASSED`/`FAILED`/`NOT_RUN`. Un paso no ejecutado no se convierte en éxito.
