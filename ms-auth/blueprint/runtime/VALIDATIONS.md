# Validaciones

| Validación | Comando/fase | Qué demuestra |
|---|---|---|
| Especificación | `validate-spec`, también `plan` | Esquema publicado y reglas semánticas del runtime. |
| Grafo | `plan`, `check-plan`, `validate-run` | IDs duplicados, dependencias inexistentes y ciclos. |
| Nombre | especificación/plan | Convención kebab-case en minúsculas. |
| Entregables | `complete`, `validate-run` | Existencia; rutas relativas sin `..` y sin escape por resolución/symlink. |
| Alcance de rol | `start` y mutación terminal | Archivos modificados desde el snapshot deben coincidir con `allowedFiles`. Snapshot de metadatos, no contenido; revisar diff manualmente. |
| Enlaces Markdown | `check-links`, `validate-run` | Existencia de enlaces relativos locales. |
| Scaffold | `validate-run` | Archivos iniciales requeridos, symlinks y archivos sensibles (.env no de ejemplo, claves privadas). No rechaza `target/` creado por un build posterior. |
| Maven/Java/arquitectura/seguridad/aceptación | plugins | `NOT_RUN` hasta integrar un comando y ejecutarlo con evidencia. |

Comandos comprobados desde raíz del repositorio:

```powershell
python ms-auth/blueprint/runtime/cli.py validate-spec --spec ms-auth/blueprint/runtime/spec/examples/location-catalog.json
python ms-auth/blueprint/runtime/cli.py check-plan --plan ms-auth/blueprint/runtime/runs/<run-id>/plan.json
python ms-auth/blueprint/runtime/cli.py check-links --root ms-auth/blueprint
python ms-auth/blueprint/runtime/cli.py validate-run --run-id <run-id>
python -m unittest discover -s ms-auth/blueprint/runtime/tests -v
```

El runtime tiene un validador propio, sin dependencia externa, que soporta el subconjunto de Draft 2020-12 usado en el esquema: refs locales `$defs`, tipos (incluida lista de tipos), `const`, campos requeridos, `properties`, `additionalProperties`, patrón, enum, longitudes de string, límites de arrays, `uniqueItems` e `items`. Además aplica unicidad semántica desde Python. No interpreta todos los keywords de Draft 2020-12 ni valida `format` genéricamente. El esquema del runtime debe limitarse a ese subconjunto.

Exit code 0 significa que el comando terminó sin fallos registrados; no significa que se ejecutaran validaciones con estado `NOT_RUN`. `validate-run` devuelve error si alguna comprobación está `FAILED`, pero las `NOT_RUN` quedan visibles en JSON e informe y no se cuentan como aprobadas. `complete` solo admite el literal `PASSED`; úsalo únicamente tras revisar y ejecutar los criterios del entregable.
