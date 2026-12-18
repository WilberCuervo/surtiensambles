# Flujo operativo

Desde PowerShell, en la raíz del repositorio. Usa un workspace nuevo y un identificador único por ejecución:

```powershell
$runtime = "ms-auth/blueprint/runtime/cli.py"
$spec = "ms-auth/blueprint/runtime/spec/examples/location-catalog.json"
$service = "generated-services/location-catalog-20261023"
$run = "location-catalog-20261023"
python $runtime validate-spec --spec $spec
python $runtime generate --spec $spec --destination $service
python $runtime plan --spec $spec --workspace $service --run-id $run
python $runtime status --run-id $run
python $runtime check-plan --plan "ms-auth/blueprint/runtime/runs/$run/plan.json"
```

Antes de cada cambio de estado consulta `python $runtime <command> --help`; las opciones vigentes también están disponibles con `python $runtime --help`. `generate` rechaza destinos existentes. `plan` guarda una copia de la especificación, plan, estado e instrucciones por rol. No lanza agentes.

## Handoff y resultado

Lee `runs/<id>/instructions/Txx.md`, el estado, el contrato común `blueprint/agents/ROLE_CONTRACT.md` y la instrucción del rol. Solo comienza una tarea `READY`. El comando `start` registra inicio y una instantánea de los metadatos de archivos para controlar el alcance del rol. Solo puede existir una tarea `IN_PROGRESS` en una ejecución: esto evita que los cambios de un operador se atribuyan a dos roles a la vez.

El rol trabaja en el workspace del proyecto y crea sus entregables. Para finalizar, todos los entregables declarados deben existir; el runtime rechaza archivos modificados fuera de `allowedFiles` y pide registrar una validación realmente ejecutada:

```powershell
python $runtime start --run-id $run --task-id T00
# El rol realiza el análisis y escribe el entregable requerido.
python $runtime complete --run-id $run --task-id T00 --validation PASSED --details "Criterios revisados; evidencia en .codex-workflow/requirements-review.md"
```

Si falta información/entregable o hay un impedimento, registra el bloqueo concreto. Luego `unblock` permite volver a `READY` cuando sus dependencias estén completas; consulta estado y reanuda el mismo run:

```powershell
python $runtime block --run-id $run --task-id T01 --reason "Falta el contrato de persistencia requerido para decidir el adaptador"
python $runtime status --run-id $run
python $runtime unblock --run-id $run --task-id T01
python $runtime start --run-id $run --task-id T01
```

`fail --reason` registra una tarea ejecutada que no pasó; `retry` la devuelve a `READY` si las dependencias siguen completas. No uses `complete` con validaciones no ejecutadas; esa opción solo admite `PASSED`. Ante estado incompleto, bloquea y explica qué falta.

## Validación e informe

```powershell
python $runtime validate-run --run-id $run
python $runtime status --run-id $run
python $runtime report --run-id $run
```

`validate-run` persiste y clasifica cada comprobación como `PASSED`, `FAILED` o `NOT_RUN`. El informe también muestra estados de tareas, bloqueos y validaciones pendientes. Las tareas completadas requieren entregables presentes y alcance de archivos aprobado. Maven, pruebas Java y revisiones especializadas quedan `NOT_RUN` salvo que un actor los ejecute y se añada un validador con evidencia. Generar handoffs no es ejecutar agentes; el informe jamás lo infiere.

Los comandos anteriores corresponden al CLI inspeccionado. La fecha e ID del bloque son solo ejemplo y deben cambiarse para una demo nueva. La ruta exacta debe ser inexistente antes de `generate`.
