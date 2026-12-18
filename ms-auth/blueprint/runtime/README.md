# Runtime local del blueprint

Runtime local y reanudable, escrito con la biblioteca estándar de Python (Python 3.10 o posterior). No instala paquetes ni necesita Docker o red para sus pruebas. El ejemplo es `spec/examples/location-catalog.json`.

Ejecuta desde la raíz del repositorio en PowerShell:

```powershell
$runtime = "ms-auth/blueprint/runtime/cli.py"
$spec = "ms-auth/blueprint/runtime/spec/examples/location-catalog.json"
python $runtime --help
python $runtime validate-spec --spec $spec
python $runtime check-links --root ms-auth/blueprint
python -m unittest discover -s ms-auth/blueprint/runtime/tests -v
```

Flujo mínimo reproducible; el scaffold y el workspace deben ser nuevos y el run ID no debe existir:

```powershell
$service = "generated-services/location-catalog-run"
$run = "location-catalog-run"
python $runtime generate --spec $spec --destination $service
python $runtime plan --spec $spec --workspace $service --run-id $run
python $runtime status --run-id $run
python $runtime check-plan --plan "ms-auth/blueprint/runtime/runs/$run/plan.json"
```

El estado persistido vive en `ms-auth/blueprint/runtime/runs/<run-id>/` (ignorado por Git). El directorio se conserva para reanudar. No se debe reutilizar un ID. Solo un operador debe escribir en una ejecución a la vez.

El runtime prepara handoffs y valida estados; no invoca agentes. Codex o un operador debe leer el handoff, iniciar la tarea, producir el trabajo y registrar el resultado. No se marca `COMPLETED` sin todos los entregables y `--validation PASSED`. Los detalles de ejecución, bloqueo, reanudación e informes están en [EXECUTION_FLOW.md](EXECUTION_FLOW.md) y [STATE_MODEL.md](STATE_MODEL.md).

El validador JSON Schema implementa el subconjunto usado por este blueprint: refs locales a `$defs`, `type`, `const`, `required`, `properties`, `additionalProperties`, `pattern`, `enum`, `minLength`, `maxLength`, `minItems`, `maxItems`, `uniqueItems` e `items`, más unicidad semántica implementada por Python. No es un validador general de Draft 2020-12 ni valida `format`. Las comprobaciones Java/Maven, arquitectura, seguridad y aceptación se informan como `NOT_RUN` hasta incorporar y ejecutar validadores reales. Consulte [VALIDATIONS.md](VALIDATIONS.md).

La generación escribe solamente el scaffold genérico descrito en [GENERATION.md](GENERATION.md). No copia código, configuración, datos o secretos de `ms-auth`.

Para el proceso completo de preparación, trabajo por roles, estados, validación y entrega, consulta el [manual operativo multiagente](../AGENTIC_DEVELOPMENT_MANUAL.md).
