# Manual operativo de desarrollo multiagente

Este manual guía a una persona desde el levantamiento de requisitos hasta la revisión de entrega con el runtime de `ms-auth/blueprint/runtime/`. Está escrito para ejecutarse desde la raíz del repositorio Surtiensambles en PowerShell. Los roles son instrucciones de trabajo; el CLI prepara handoffs y mantiene estado, pero **no invoca agentes de IA**. Codex, otro agente habilitado por la sesión o una persona debe realizar cada tarea y aportar evidencia.

## Antes de empezar

- No modifiques `ms-auth` para implementar el nuevo dominio. El scaffold debe quedar en un directorio independiente.
- No reutilices ni sobrescribas un scaffold o `run-id` existente.
- No copies secretos, `.env`, claves, datos ni lógica de negocio de otro servicio.
- Revisa el `AGENTS.md` raíz y las instrucciones del microservicio antes de cambiar archivos. Conserva cambios preexistentes y no hagas commits sin solicitud.
- Cada tarea debe tener un dueño y trabajar dentro de `allowedFiles`. El runtime detecta cambios por instantánea de metadatos, no por contenido; revisa el diff antes de cerrar.
- `complete --validation PASSED` es una declaración de quien ejecuta. El CLI comprueba estado, entregables y rutas, pero no ejecuta pruebas de aceptación del microservicio.

## Diagrama general

```mermaid
flowchart TD
  R[Requisitos y especificación] --> V[Runtime: validate-spec]
  V --> G[Runtime: generar scaffold]
  G --> P[Runtime: plan, estado y handoffs]
  P --> H[Codex/persona lee handoff y ejecuta tarea real]
  H --> D{Entregables + criterios + evidencia revisados}
  D -->|Sí| C[Runtime: complete PASSED]
  D -->|No, hay impedimento| B[Runtime: block]
  D -->|Trabajo falló| F[Runtime: fail]
  C --> N[Runtime: desbloquea dependientes por DAG]
  B --> U[Resolver impedimento y runtime: unblock]
  F --> Y[Corregir y runtime: retry]
  U --> H
  Y --> H
  N --> H
  C --> Q[Runtime: validate-run y report]
```

El bloque `Runtime` es automatización del CLI. Levantar requisitos, decidir contratos, escribir código, ejecutar Maven/controles especializados y evaluar evidencia requiere intervención externa. `plan` imprime expresamente que no se invocó ningún agente.

## Grafo real de tareas

El runtime genera diez tareas fijas. Los IDs y fases no son nombres que el usuario deba inventar; comprueba siempre el plan producido para el proyecto.

```mermaid
flowchart LR
  T00[T00 Orchestrator: requisitos] --> T01[T01 Architecture: diseño]
  T01 --> T02[T02 Architecture: contratos]
  T02 --> T03[T03 Backend]
  T02 --> T04[T04 Database]
  T02 --> T05[T05 Security]
  T03 --> T05
  T02 --> T06[T06 DevOps]
  T04 --> T06
  T03 --> T07[T07 Testing]
  T04 --> T07
  T05 --> T07
  T05 --> T08[T08 Documentation]
  T06 --> T08
  T07 --> T08
  T08 --> T09[T09 Orchestrator: revisión final]
```

Backend y Base de datos no dependen entre sí una vez completado T02. Seguridad depende de contratos y Backend; DevOps, de contratos y Base de datos; Testing, de Backend, Base de datos y Seguridad. El runtime, sin embargo, permite **una sola tarea `IN_PROGRESS` por ejecución**. Aunque dos tareas independientes puedan estar `READY`, completa o bloquea una antes de iniciar la otra. No ejecutes en paralelo escrituras en el workspace asociado al run: contaminarían la comprobación de alcance.

## Etapa 1. Preparación del entorno

- **Objetivo:** comprobar herramientas, ubicación, instrucciones y destino antes de crear archivos.
- **Responsable:** desarrollador/orquestador.
- **Entradas:** checkout de Surtiensambles, `AGENTS.md`, blueprint.
- **Comandos exactos:**

```powershell
Set-Location C:\proyectos\gitproyectos\surtiensambles
git status --short
python --version
$runtime = "ms-auth/blueprint/runtime/cli.py"
Test-Path $runtime
python $runtime --help
python -m unittest discover -s ms-auth/blueprint/runtime/tests -v
```

- **Instrucciones para Codex o el agente:** lee `AGENTS.md`, el índice de [blueprint](README.md), [MASTER_PROMPT.md](MASTER_PROMPT.md), [agents/ROLE_CONTRACT.md](agents/ROLE_CONTRACT.md), [agents/WORKFLOW.md](agents/WORKFLOW.md), los perfiles de rol y los documentos runtime enlazados. Comprueba `git status --short`; conserva modificaciones existentes. Usa Python 3.10 o posterior. El runtime usa la biblioteca estándar, no necesita Docker ni red. Java 21 y Maven no son necesarios para el CLI, pero sí para validar/build del proyecto generado.
- **Archivos de salida esperados:** ninguno; esta etapa es de inspección.
- **Validación de salida:** `python --version` muestra 3.10+; `Test-Path` devuelve `True`; `--help` lista `validate-spec`, `plan`, `status`, `start`, `complete`, `block`, `fail`, `unblock`, `retry`, `validate-run`, `report`, `generate`, `check-plan`, `check-links`; la suite termina con `OK`.
- **Criterio para avanzar:** el runtime responde y el estado Git fue revisado.
- **Errores frecuentes y recuperación:** si `python` no está disponible, instalar/seleccionar Python conforme a las reglas locales o pedir que el entorno lo habilite; no declarar pruebas pasadas. Si el runtime no existe, confirmar checkout/ruta antes de continuar. No correr comandos destructivos para limpiar Git.

## Etapa 2. Definición del nuevo microservicio

- **Objetivo:** transformar necesidades de negocio en una especificación trazable y validable.
- **Responsable:** dueño de producto/dominio con Orquestador; Arquitectura apoya contratos y límites.
- **Entradas:** objetivo del servicio, actores, reglas, exclusiones, consumidores, datos, restricciones y criterios verificables.
- **Comandos exactos:**

```powershell
$specDir = "project-specs"
New-Item -ItemType Directory -Path $specDir -Force | Out-Null
$spec = Join-Path $specDir "<service-name>.json"
if (Test-Path $spec) { throw "El archivo ya existe; elige una ruta nueva para conservarlo" }
Copy-Item "ms-auth/blueprint/runtime/spec/examples/location-catalog.json" $spec
notepad $spec
python $runtime validate-spec --spec $spec
```

Sustituye `<service-name>` por un nombre de archivo kebab-case; por ejemplo `catalogo-bodegas.json`. Mantén el borrador en `project-specs/`, separado del scaffold y de `ms-auth`. Si la ruta ya existe, selecciona otra; no sobrescribas el archivo. Reemplaza por completo los datos del ejemplo: úsalo solo para ver la forma JSON, no copies su dominio de ubicaciones.

- **Instrucciones para Codex o el agente:** antes de editar el JSON, levanta y aclara: (a) `serviceName` en kebab-case minúsculo, sin prefijo `ms-`; (b) `domain`, `description`, responsabilidades y exclusiones; (c) `features` con IDs únicos `F-001`, etc.; (d) `entities`, campos y ciclo de vida; (e) `apiContracts` con método, ruta, propósito, autenticación `none`, `required` o `to-be-defined`, y DTO cuando estén definidos; (f) `integrations` con protocolo admitido por el esquema; (g) `securityRequirements` sin secretos; (h) `persistence` (`engine`, `reactive`, `migrationStrategy`); (i) restricciones técnicas; (j) criterios `AC-001` únicos y verificables. No conviertas dudas en requisitos supuestos. Lee [service-spec.schema.json](runtime/spec/service-spec.schema.json) y contrasta el objeto de ejemplo. El validador propio soporta el subconjunto documentado en [runtime/VALIDATIONS.md](runtime/VALIDATIONS.md), no todo Draft 2020-12.
- **Archivos de salida esperados:** `project-specs/<service-name>.json` con todos los campos obligatorios; IDs de features y criterios únicos; nombres de entidades y contratos coherentes.
- **Validación de salida:** `validate-spec` imprime `status: PASSED`, `errors: []` y el nombre. Exit code distinto de cero o lista `errors` requiere corregir el JSON y ejecutar de nuevo.
- **Criterio para avanzar:** requisitos, exclusiones y criterios aceptados por el dueño del dominio y la especificación valida.
- **Errores frecuentes y recuperación:** nombre fuera de patrón; campo obligatorio ausente; propiedades adicionales; enum no permitido; método HTTP/protocolo inválido; IDs duplicados; texto por debajo de longitud mínima. Usa el mensaje del validador, corrige el JSON y repite `validate-spec`. `format` de JSON Schema no es validado genéricamente; evita depender de esa palabra clave.

## Etapa 3. Generación del proyecto

- **Objetivo:** crear un scaffold genérico y separado para el futuro servicio.
- **Responsable:** Runtime (generación); desarrollador inspecciona el resultado.
- **Entradas:** especificación validada y ruta nueva, independiente.
- **Comandos exactos:**

```powershell
$service = "generated-services/<service-name>"
if (Test-Path $service) { throw "Destino existente; elige un destino nuevo" }
python $runtime generate --spec $spec --destination $service
Get-ChildItem $service -Recurse -File | Select-Object -ExpandProperty FullName
```

- **Instrucciones para Codex o el agente:** consulta primero `python $runtime generate --help`. En el repositorio solo se admiten destinos dentro de `generated-services/`; se prohíben la raíz del repo, `ms-auth` y el blueprint. El generador también puede recibir un destino fuera del checkout si existe autorización/ubicación adecuada. No uses un destino existente ni apuntes a una carpeta con datos.
- **Archivos de salida esperados:** `pom.xml`, `README.md`, `.gitignore`, `src/main/resources/application.yaml`, clase Spring Boot, `package-info.java` para raíz/domain/application/infrastructure, paquete inicial de `src/test/java`, `docs/README.md`, `.codex-workflow/specification.json` y `.codex-workflow/GENERATION_MANIFEST.md`. El template actual usa Java 21, Spring Boot 3.5.14 y WebFlux; comprueba la versión del template antes de adoptarla en otro proyecto.
- **Validación de salida:** confirma la lista de archivos, diff/estado Git y manifest. El runtime rechaza un destino existente con exit code 2; una prueba de regresión verifica que el contenido existente no cambia. La generación no copia código, configuración, bases ni secretos de `ms-auth`; no implementa controladores, persistencia o funcionalidad de autenticación.
- **Criterio para avanzar:** el scaffold está bajo la ruta independiente esperada, contiene solo el esqueleto genérico y su copia de especificación coincide con la aprobada.
- **Errores frecuentes y recuperación:** destino ya existente: elige otro, nunca borres el previo para reintentar. Destino local al repositorio fuera de `generated-services/`: cambia la ruta. Si falla generación a mitad, el CLI conserva el scaffold parcial para inspección; no lo elimina automáticamente. Revisa antes de decidir manualmente cómo proceder.

## Etapa 4. Creación y planificación de la ejecución

- **Objetivo:** crear un run persistente y revisar su grafo, responsables, entradas y entregables.
- **Responsable:** Runtime crea plan/handoffs; Orquestador inspecciona y organiza trabajo.
- **Entradas:** especificación validada y scaffold existente; `run-id` único de 3–80 caracteres, kebab-case minúsculo.
- **Comandos exactos:**

```powershell
$run = "<service-name>-<fecha>-01"
if (Test-Path "ms-auth/blueprint/runtime/runs/$run") { throw "run-id existente; elige otro" }
python $runtime plan --spec $spec --workspace $service --run-id $run
python $runtime check-plan --plan "ms-auth/blueprint/runtime/runs/$run/plan.json"
python $runtime status --run-id $run
Get-ChildItem "ms-auth/blueprint/runtime/runs/$run/instructions" -File
```

- **Instrucciones para Codex o el agente:** lee `plan.json`, `state.json` y `instructions/`. Para cada tarea verifica ID, `phase`, `role`, `dependencies`, `inputs`, `allowedFiles`, `deliverables` y `acceptanceCriteria`. Abre el handoff exacto, por ejemplo `T03-backend.md`, el contrato común y el perfil de rol enlazado. Los handoffs son instrucciones, no evidencia de que un agente se haya ejecutado.
- **Archivos de salida esperados:** `runtime/runs/<run-id>/plan.json`, `state.json`, `specification.json`, handoffs `Txx-<role>.md`; el workspace no se cambia en esta etapa.
- **Validación de salida:** `check-plan` entrega `PASSED`, `errors: []`. Estado inicial esperado: T00 `READY`; tareas con dependencias incompletas `BLOCKED`. La ejecución demostrativa `location-catalog-closeout-20261023-a1` muestra el mismo plan fijo y conserva su informe para consulta.
- **Criterio para avanzar:** grafo sin dependencias inexistentes/ciclos y una primera tarea `READY` identificada.
- **Errores frecuentes y recuperación:** `plan` requiere que el workspace ya exista; ejecuta primero `generate`. No sobrescribe un run existente; elige otro ID. Si el plan reporta errores, no alteres JSON persistido a mano para forzar avance: inspecciona versión/schema y corrige el origen.

## Etapa 5. Ejecución del flujo de trabajo

- **Objetivo:** ejecutar las tareas aprobadas en orden según el DAG, con evidencia y rutas asignadas.
- **Responsable:** cada rol lleva su tarea; el Orquestador integra. La herramienta disponible en la sesión puede ejecutar subagentes solo si se comprueba y usa explícitamente; el runtime no los ejecuta.
- **Entradas:** tarea `READY`, handoff, estado, especificación, perfil del rol, contrato común, decisiones previas y workspace.
- **Comandos exactos:** para cada tarea lista usa `start`, produce trabajo y registra uno de los resultados:

```powershell
python $runtime start --run-id $run --task-id T00
# Codex/persona hace el trabajo real y crea los entregables del plan.
python $runtime complete --run-id $run --task-id T00 --validation PASSED --details "Evidencia: <archivo>; criterios revisados y comandos ejecutados"
```

Si se bloquea, usa `block --reason`; si el trabajo falla, usa `fail --reason`. Consulta [Etapa 6](#etapa-6-gestión-de-estados-y-bloqueos) para reanudar.

- **Instrucciones para Codex o el agente:** entrega al agente externo el texto de `instructions/Txx-<role>.md`, la especificación congelada, `ROLE_CONTRACT.md`, el perfil de rol y dependencias completadas. Indica workspace/ruta absoluta y recuerda sus globs `allowedFiles`. Solicita informe con formato de `ROLE_CONTRACT.md`, incluyendo comandos y resultados reales o `NOT_RUN`. Revisa `git status`, diff y todos los criterios antes de cerrar.
- **Archivos de salida esperados:** los indicados por la tarea, usualmente `.codex-workflow/*.md`, además del código/pruebas asignados. El plan generado es la fuente de verdad; resumen del DAG:
  - **T00 Orchestrator — requisitos:** sin dependencias; `.codex-workflow/requirements-review.md` mapea spec, aceptación, supuestos y desconocidos.
  - **T01 Architecture — diseño:** depende de T00; `.codex-workflow/architecture.md`, límites de dominio, capas, puertos/adaptadores, decisiones y riesgos; no edita implementación.
  - **T02 Architecture — contratos:** depende de T01; `.codex-workflow/contracts.md`, contratos de API, persistencia, integraciones y seguridad, marcando decisiones faltantes.
  - **T03 Backend — comportamiento:** depende de T02; `.codex-workflow/backend-report.md`; cambia solamente globs Backend del plan (dominio/aplicación/entrypoints y tests de dominio/aplicación). Incluye tests de lógica.
  - **T04 Database — persistencia:** depende de T02; `.codex-workflow/database-report.md`; toca solo adaptadores driven, migraciones nuevas y tests de persistencia asignados. No edita migraciones aplicadas ni datos.
  - **T05 Security — controles:** depende de T02 y T03; `.codex-workflow/security-review.md`; revisa/implementa seguridad asignada, casos negativos y secretos; no incorpora JWT/RBAC/MFA por defecto.
  - **T06 DevOps — ejecución/despliegue:** depende de T02 y T04; `.codex-workflow/devops-report.md`; Docker/config/deployment docs dentro de globs; documenta variables sin valores secretos y respeta Windows/WSL2.
  - **T07 Testing — verificación:** depende de T03, T04 y T05; `.codex-workflow/testing-report.md`; tests/config de pruebas, comandos y salidas reales; no modifica producción por defecto.
  - **T08 Documentation — documentación final:** depende de T05, T06 y T07; `.codex-workflow/documentation-report.md` y docs asignados; coteja implementación, contratos, pruebas y configuración.
  - **T09 Orchestrator — revisión final:** depende de T08; `.codex-workflow/final-review.md`, diff, criterios, riesgos, pendientes y recomendación de entrega.
- **Validación de salida:** al completar se comprueba existencia de entregables, task `IN_PROGRESS`, declaración `PASSED` y cambios dentro de los globs. El rol/orquestador debe validar criterios técnicos y ejecución de pruebas por separado: `complete` no corre Maven ni certifica contenido.
- **Criterio para avanzar:** task cerrada con entregables no vacíos, criterios cubiertos con evidencia, dependientes pasan a `READY` cuando todas sus dependencias están `COMPLETED`.
- **Errores frecuentes y recuperación:** no inicies tareas `BLOCKED`; espera dependencias. El CLI rechaza una segunda tarea en `start` mientras otra está `IN_PROGRESS`; termina, bloquea o falla la actual antes. Si el archivo queda fuera de globs, no declares éxito: revisa asignación del plan con Orquestador y realiza el cambio solo tras asignación explícita/nueva tarea. La ejecución paralela está descrita conceptualmente en `agents/WORKFLOW.md`, pero no está soportada para tareas `IN_PROGRESS` simultáneas por este runtime.

## Etapa 6. Gestión de estados y bloqueos

- **Objetivo:** reflejar el progreso verificable sin saltar gates.
- **Responsable:** Runtime registra transiciones; responsable de la tarea proporciona razón/evidencia.
- **Entradas:** `run-id`, task ID y estado actual leído con `status`.
- **Comandos exactos:**

```powershell
python $runtime status --run-id $run
python $runtime start --run-id $run --task-id T01
python $runtime block --run-id $run --task-id T01 --reason "Falta decisión de unicidad de código; requiere aprobación de dominio"
python $runtime unblock --run-id $run --task-id T01
python $runtime fail --run-id $run --task-id T01 --reason "La prueba ejecutada falló: <resumen y evidencia>"
python $runtime retry --run-id $run --task-id T01
```

Completar requiere entregables y PASSED:

```powershell
python $runtime complete --run-id $run --task-id T01 --validation PASSED --details "<criterios y evidencia real>"
```

- **Instrucciones para Codex o el agente:** estados reales: `PENDING`, `READY`, `IN_PROGRESS`, `BLOCKED`, `COMPLETED`, `FAILED`. Resultados: `PASSED`, `FAILED`, `NOT_RUN`. Inicia solo `READY`; `complete` solo acepta la declaración `PASSED`. Una tarea con trabajo que falla usa `fail`; una dependencia/decisión/entregable ausente usa `block` con explicación concreta. `retry` cambia `FAILED` a `READY` si las dependencias siguen completas. `unblock` cambia bloqueo manual resuelto a `READY`, también exige dependencias completadas. Al cerrar dependencia, el runtime actualiza automáticamente tareas bloqueadas únicamente por “Waiting for required dependencies”; no es necesario `unblock` para esos bloqueos automáticos.
- **Archivos de salida esperados:** `state.json` y `plan.json` actualizados de forma atómica; evento de transición. Un `block` guarda motivo; un `fail` guarda resultado `FAILED`.
- **Validación de salida:** vuelve a ejecutar `status` y confirma estados, razón/evento, `validationResult` y dependencias. La demo existente muestra T01 `block` por `architecture.md` faltante, `unblock`, `start`, creación de documento y `complete`; puede consultarse con run ID `location-catalog-closeout-20261023-a1`.
- **Criterio para avanzar:** causa del bloqueo resuelta, deliverables listos y criterios examinados. Un entregable ausente impide completar; crea el archivo requerido si procede o bloquea describiendo qué decisión/evidencia falta.
- **Errores frecuentes y recuperación:** `cannot start from BLOCKED`: termina dependencias. `Cannot unblock while required dependencies are incomplete`: no fuerces estado; completa la cadena anterior. `Required deliverables are missing`: crea los documentos/código solicitados o registra bloqueo. `outside its allowed paths`: inspecciona cambios y coordinación de archivos. No edites `state.json` a mano para simular transiciones.

### Ciclo de vida de tarea

```mermaid
stateDiagram-v2
  [*] --> PENDING
  PENDING --> READY: dependencias COMPLETED
  PENDING --> BLOCKED: espera dependencias
  BLOCKED --> READY: dependencias completas o unblock manual
  READY --> IN_PROGRESS: start (único activo del run)
  READY --> BLOCKED: bloqueo manual
  IN_PROGRESS --> COMPLETED: entregables + alcance + operador PASSED
  IN_PROGRESS --> BLOCKED: bloqueo con razón
  IN_PROGRESS --> FAILED: fail con razón
  FAILED --> READY: retry y dependencias completas
```

### Bloqueo y reanudación

```mermaid
flowchart LR
  A[READY] -->|start| B[IN_PROGRESS]
  B -->|falta entregable/decisión| C[BLOCKED + razón persistida]
  C -->|resolver causa y comprobar dependencias| D[unblock: READY]
  D -->|mismo run-id, start| B
  B -->|criterios y evidencia satisfechos| E[complete: COMPLETED]
```

## Etapa 7. Validación técnica

- **Objetivo:** demostrar de forma honesta validez de la especificación, grafo, enlaces, scaffold, código y aceptación.
- **Responsable:** Runtime para comprobaciones implementadas; agentes Backend/Database/Testing/Security/DevOps y Orquestador para validaciones de proyecto.
- **Entradas:** spec, plan/run, workspace, pruebas definidas y dependencias reales de validación.
- **Comandos exactos:**

```powershell
python $runtime validate-spec --spec $spec
python $runtime check-plan --plan "ms-auth/blueprint/runtime/runs/$run/plan.json"
python $runtime check-links --root ms-auth/blueprint
python $runtime validate-run --run-id $run
python -m unittest discover -s ms-auth/blueprint/runtime/tests -v
```

Desde raíz del nuevo servicio, si Java y Maven están disponibles:

```powershell
mvn test
mvn verify
```

- **Instrucciones para Codex o el agente:** usa `PASSED` solo si se ejecutó la comprobación y su resultado lo soporta; `FAILED` es prueba/validación ejecutada y fallida; `NOT_RUN` indica que no se ejecutó o no hay mecanismo integrado. El runtime automáticamente valida schema/semántica de spec, nombre, grafo, enlaces locales del blueprint/workspace, estructura inicial, archivos sensibles/symlinks, entregables y alcance registrado. `validate-run` guarda resultados y crea `report.md`/`report.json`. Los plugins `java-maven-build`, `hexagonal-architecture`, `security-review` y `acceptance-tests` están declarados como `NOT_RUN`; actualmente `validate-run` no los invoca ni recoge su salida. Maven/pytest/seguridad deben ejecutarlos los responsables, reportando comando, resultado y logs seguros en su entregable.
- **Archivos de salida esperados:** JSON en consola; `state.validations`, `report.md` y `report.json` bajo `runs/<id>/`. Informes de tareas con comandos exactos y resultados.
- **Validación de salida:** código de salida 0 no transforma `NOT_RUN` en éxito; examina cada fila. `validate-run` sale no cero si hay `FAILED`, pero puede terminar con 0 aun si quedan `NOT_RUN`. Pruebas Java unitarias cubren reglas/casos; integración necesita servicios de prueba (por ejemplo PostgreSQL) según el proyecto. Arquitectura y seguridad requieren pruebas/revisión real conforme a los requisitos y herramientas disponibles.
- **Criterio para avanzar:** todas las verificaciones obligatorias del proyecto pasan o quedan como brechas aceptadas explícitamente por el dueño; ninguna validación no ejecutada se presenta como aprobada.
- **Errores frecuentes y recuperación:** un link local roto se corrige en el documento o ruta enlazada; estructura faltante requiere revisar generación; archivo sensible debe retirarse de forma segura y rotar credenciales si fuera real, sin mostrar su contenido; error Maven debe reproducirse y corregirse, no etiquetarse `NOT_RUN`. No expongas secretos al copiar logs al informe.

**Nota de alcance Maven:** el plan actual no incluye `target/**` en los globs permitidos de Backend, Base de datos o Testing. Maven puede crear esos archivos durante una tarea y el control de alcance puede impedir `complete`. Antes de `start`, revisa si ya existe `target/`; si no existía y el build de esta tarea lo creó, registra los resultados y ejecuta `mvn clean` para retirar solo esa salida generada antes de completar. No limpies un `target/` preexistente ni archivos cuya procedencia no esté clara: bloquea la tarea y pide al Orquestador una decisión de alcance. `.gitignore` evita añadir `target/` a Git, pero no lo excluye del snapshot del runtime.

## Etapa 8. Entrega final

- **Objetivo:** consolidar cambios, evidencia, riesgos y disposición para revisión/despliegue.
- **Responsable:** Orquestador con revisión de roles relevantes y desarrollador dueño.
- **Entradas:** todos los informes, report, estado, diff, pruebas y criterios.
- **Comandos exactos:**

```powershell
python $runtime validate-run --run-id $run
python $runtime report --run-id $run
python $runtime status --run-id $run
git status --short
git diff --check
Get-ChildItem $service -Recurse -File | Select-Object -ExpandProperty FullName
```

- **Instrucciones para Codex o el agente:** contrasta cada `AC-*` con código/documento/prueba y enlaza evidencia; verifica endpoints, persistencia, configuración y límites de seguridad contra implementación real. Revisa secretos por nombres/tipo/configuración sin abrir ni imprimir credenciales; confirma que `.env`, claves y datos no se agregaron. Revisa cambios no relacionados y conserva el trabajo previo. Revisión/despliegue requieren aprobación y validaciones propias del equipo; un reporte con `NOT_RUN` no basta para producción.
- **Archivos de salida esperados:** `.codex-workflow/final-review.md`, report del runtime, diff final, estado Git y limitaciones/decisiones pendientes. No se hace commit salvo petición expresa.
- **Validación de salida:** report diferencia secciones `Passed`, `Failed`, `Not run`, estados y tareas pendientes. Cada `COMPLETED` tiene entregables presentes y alcance PASSED. `git status` identifica archivos del servicio y cambios ajenos.
- **Criterio para avanzar:** criterios requeridos aprobados con evidencia o aceptación explícita de brechas; no hay fallos críticos sin resolver; documentos coinciden con código; responsable decide si revisión/despliegue es procedente.
- **Errores frecuentes y recuperación:** conteo `COMPLETED` no es prueba de calidad; revisa evidencia. `NOT_RUN` no es aprobado. Si archivos no autorizados aparecen, detén entrega y resuelve alcance sin descartar trabajo ajeno. No publiques el servicio desde este flujo automáticamente.

## Etapa 9. Reanudación de un proyecto

- **Objetivo:** continuar el mismo run, sin duplicar tareas o reemplazar historial.
- **Responsable:** Orquestador/operador.
- **Entradas:** `run-id` previo, workspace presente, estado y run directory.
- **Comandos exactos:**

```powershell
$run = "<run-id-existente>"
python $runtime status --run-id $run
python $runtime report --run-id $run
Get-Content "ms-auth/blueprint/runtime/runs/$run/plan.json"
Get-Content "ms-auth/blueprint/runtime/runs/$run/state.json"
Get-ChildItem "ms-auth/blueprint/runtime/runs/$run/instructions" -File
```

- **Instrucciones para Codex o el agente:** localiza la siguiente tarea `READY`; comprueba sus dependencias `COMPLETED`, entregables y cambios previos. Si existe una tarea `IN_PROGRESS`, el runtime exige terminarla, bloquearla o fallarla antes de iniciar otra. Relee handoff y reportes previos. Si `FAILED`, investiga evidencia y solo luego `retry`. Si manualmente `BLOCKED`, resuelve causa y usa `unblock`. No crees otro run salvo que sea un proyecto/iteración realmente independiente; `plan` rechaza run ID existente.
- **Archivos de salida esperados:** actualizaciones al mismo `state.json`, eventos, entregables nuevos y report actualizado; historial preservado.
- **Validación de salida:** `status` e informe describen la tarea reanudada y dependencias sin duplicación. El workspace registrado debe seguir disponible; no apuntes el run existente a otra carpeta.
- **Criterio para avanzar:** una tarea `READY` identificada y sus entradas/resultados anteriores entendidos.
- **Errores frecuentes y recuperación:** run desconocido o corrupto: verifica ID exacto y que no se haya editado JSON; recupera desde copia de seguridad si existe. Workspace ausente: restáuralo/recupéralo sin borrar el run. No vuelvas a generar en su destino porque `generate` rechaza existentes.

## Etapa 10. Inicio de un proyecto posterior

- **Objetivo:** reutilizar estándares y controles sin heredar el dominio ni el estado de otro servicio.
- **Responsable:** nuevo Orquestador y dueño de producto.
- **Entradas:** requisitos del nuevo servicio, blueprint actual y un nuevo conjunto de identificadores.
- **Comandos exactos:** repite etapas 1–4 con nuevos valores, por ejemplo:

```powershell
python $runtime validate-spec --spec $spec
python $runtime generate --spec $spec --destination "generated-services/<nuevo-service>"
python $runtime plan --spec $spec --workspace "generated-services/<nuevo-service>" --run-id "<nuevo-service>-<fecha>-01"
```

- **Instrucciones para Codex o el agente:** cambia dominio, responsabilidades, features, entidades, contratos, integraciones, seguridad, persistencia y criterios. Mantén arquitectura hexagonal, inversión de dependencias, dominio libre de frameworks, límites reactivos, seguridad de secretos, reglas Java y proceso de pruebas de [ARCHITECTURE_RULES.md](ARCHITECTURE_RULES.md), [CODING_STANDARDS.md](CODING_STANDARDS.md) y [DEPENDENCY_GUIDELINES.md](DEPENDENCY_GUIDELINES.md). `ms-auth` aporta patrones técnicos evaluables; sus entidades/casos de uso de identidad no se agregan a otro servicio sin requisito expreso. No transfieras reglas de otro dominio; valida los requisitos y límites del servicio destino antes de reutilizar cualquier patrón.
- **Archivos de salida esperados:** nueva especificación, scaffold, plan/run y entregables en el nuevo servicio; otros proyectos/runs intactos.
- **Validación de salida:** nombre y path nuevos; spec/plan válidos; enlaces, ownership y criterios específicos del dominio revisados.
- **Criterio para avanzar:** requisitos de ese servicio aprobados y secuencia de etapas iniciada con run ID único.
- **Errores frecuentes y recuperación:** cambiar solamente el nombre conserva datos del ejemplo. Revisa cada campo funcional; no asumas autenticación/JWT, PostgreSQL, integrations, arquitectura concreta ni reglas de otro servicio salvo requisito validado.

## Anexo A. Prompts reutilizables

Antes de enviar cualquiera, sustituye `<run-id>`, `<task-id>`, `<workspace>` y rutas por valores del run; adjunta o referencia el handoff generado y el estado actual. Todos los prompts heredan [ROLE_CONTRACT.md](agents/ROLE_CONTRACT.md), [ARCHITECTURE_RULES.md](ARCHITECTURE_RULES.md), [CODING_STANDARDS.md](CODING_STANDARDS.md), `AGENTS.md` y el perfil correspondiente. No significan que el runtime invoque una IA.

### A1. Análisis y planificación — Orquestador (T00)

```text
Actúa como Orquestador para la tarea <task-id> del run <run-id>. Lee el handoff en ms-auth/blueprint/runtime/runs/<run-id>/instructions/, specification.json, plan.json, state.json, AGENTS.md, agents/ROLE_CONTRACT.md y agents/ORCHESTRATOR.md. Verifica que la tarea está READY y sus dependencias completas; revisa git status y no alteres cambios previos.

Objetivo: mapear requisitos/features/criterios, alcance, exclusiones, supuestos, conflictos y decisiones faltantes. No implementes negocio ni modifiques fuera de allowedFiles del plan. Entrega exactamente los deliverables de la tarea bajo <workspace>, con evidencia, riesgos y siguientes dependencias. Aceptación: todos los criterios quedan trazados o marcados pendientes, ningún supuesto se presenta como hecho, el diff respeta rutas asignadas y el informe sigue ROLE_CONTRACT.md. Ejecuta validaciones solo si corresponden y anota comando/resultado real o NOT_RUN. Si no puede avanzar, informa evidencia/impacto/decisión y deja la tarea para block; no declares PASSED por generar este texto.
```

### A2. Diseño de arquitectura (T01/T02)

```text
Actúa como Arquitecto para <task-id>/<run-id>. Lee el handoff, spec, estado, requisitos previos completados, ROLE_CONTRACT.md, ARCHITECT_AGENT.md, ARCHITECTURE_RULES.md y DEPENDENCY_GUIDELINES.md. Comienza solo en READY. Para T02 no congeles contratos antes de que T01 esté COMPLETED.

Define límites y entidades aprobadas, capas, puertos/adaptadores, dirección de dependencias, flujos, contratos/decisiones asignados, riesgos y pruebas necesarias. Modifica solo allowedFiles (normalmente .codex-workflow/**); no edites código productivo, migraciones o Docker. Aceptación: trazabilidad a requisitos, dominio separado de frameworks, ambigüedades explícitas y exclusión de dominios no solicitados. Produce deliverables exactos y el informe común; registra pruebas reales o NOT_RUN. Bloquea si una decisión de dominio/tecnología impide diseño seguro.
```

### A3. Implementación backend (T03)

```text
Actúa como Backend para <task-id>/<run-id>. Lee handoff, spec, contratos completados T00–T02, ROLE_CONTRACT.md, BACKEND_AGENT.md, ARCHITECTURE_RULES.md y CODING_STANDARDS.md. Comienza solo en READY y revisa git status/diff.

Implementa las features aprobadas en dominio, aplicación y adaptadores de entrada asignados; separa DTO/modelos, valida en borde y dominio, añade pruebas unitarias pertinentes. Cambia exclusivamente allowedFiles del plan; no edites persistencia/migraciones, seguridad no asignada, Docker ni otros servicios. Entrega .codex-workflow/backend-report.md y código/tests requeridos. Aceptación: criterios trazables, dominio sin framework, errores seguros, pruebas con comandos y resultados reales. Si el contrato/regla no está definido, no inventes: documenta y solicita bloqueo.
```

### A4. Implementación de persistencia (T04)

```text
Actúa como responsable Database para <task-id>/<run-id>. Lee handoff, spec, contratos T02, decisión de modelo, ROLE_CONTRACT.md, DATABASE_AGENT.md y reglas de base de datos de AGENTS.md. Comienza solo en READY; inspecciona esquema/config/migraciones actuales antes de cambios.

Implementa exclusivamente esquema/migraciones nuevas, adaptadores y tests dentro de allowedFiles. No modifiques migraciones ya aplicadas, datos, dominio/API, infraestructura sin asignación ni otros servicios. Entrega .codex-workflow/database-report.md, esquema/relaciones/constraints/índices y evidencia. Aceptación: integridad, compatibilidad/migración y camino reactivo documentados; prueba de integración en base aislada cuando esté disponible. Registra comando real o NOT_RUN. Bloquea si motor, retención o modelo no están aprobados o hay riesgo de pérdida.
```

### A5. Revisión de seguridad (T05)

```text
Actúa como Seguridad para <task-id>/<run-id>. Lee handoff, requisitos de acceso/datos, contratos T02, implementación T03, ROLE_CONTRACT.md, SECURITY_AGENT.md y AGENTS.md. Comienza solo cuando dependencies estén COMPLETED.

Analiza amenazas, authn/authz requeridos, rutas/permisos, secretos, logging, errores y casos negativos. Modifica solo archivos del plan bajo security/configuration/tests asignados. No copies JWT/RBAC/MFA de ms-auth sin requisito aprobado; nunca leas/imprimas valores secretos ni cambies política/contratos unilateralmente. Entrega .codex-workflow/security-review.md con controles, hallazgos, mitigaciones, comandos/resultados reales y NOT_RUN. Aceptación: gaps priorizados, controles trazables y ninguna exposición sensible. Bloquea si falta política o clasificación.
```

### A6. DevOps (T06)

```text
Actúa como DevOps para T06/<run-id>. Lee handoff, especificación, contratos T02, resultado de persistencia T04, ROLE_CONTRACT.md, DEVOPS_AGENT.md, configuración del servicio e instrucciones de AGENTS.md. Comienza solo si T02 y T04 están COMPLETED.

Prepara Docker/Compose, configuración por entorno, observabilidad y documentación de despliegue solo en allowedFiles del plan. No toques dominio, esquema/migraciones, secretos, topología no acordada ni servicios ajenos. Respeta desarrollo Windows e infraestructura WSL2 cuando aplique. Entrega .codex-workflow/devops-report.md, pasos reproducibles y variables documentadas sin sus valores secretos. Aceptación: setup/health/diagnóstico y rollback descritos, sin credenciales, pruebas y comandos realmente ejecutados. Si infraestructura/permisos faltan, bloquéate con evidencia e impacto.
```

### A7. Pruebas y validación (T07)

```text
Actúa como Testing para <task-id>/<run-id>. Lee handoff, AC, contratos, implementaciones completadas T03–T05, ROLE_CONTRACT.md, TESTING_AGENT.md y estrategia del servicio. Comienza solo en READY.

Agrega/ejecuta tests unitarios, integración, API, arquitectura y negativos que correspondan, modificando solo src/test/**, configuración asignada e informe conforme al plan. No cambies código productivo, migraciones ni pipeline sin reasignación; usa datos de prueba, nunca datos reales. Entrega .codex-workflow/testing-report.md con comandos exactos, resultados, cobertura solo medida y gaps NOT_RUN. Aceptación: cada AC tiene resultado y evidencia; fallos no se ocultan. Bloquea si faltan componentes deterministas o ambiente aislado.
```

### A8. Documentación (T08)

```text
Actúa como Documentation para <task-id>/<run-id>. Lee handoff, implementación y pruebas revisadas, contratos/decisiones, ROLE_CONTRACT.md y DOCUMENTATION_AGENT.md. Comienza solo tras T05, T06 y T07 completados.

Actualiza únicamente docs/** y rutas de informe asignadas. Coteja API, DB, seguridad, pruebas y despliegue contra fuentes reales; identifica discrepancias, enlaces rotos, riesgos y pendientes. No conviertas propuestas o NOT_RUN en hechos ni publiques secretos. Entrega .codex-workflow/documentation-report.md y documentos requeridos. Aceptación: afirmaciones enlazables/verificables, documentación coherente con código y enlaces válidos. Informa comandos reales o NOT_RUN; bloquea si evidencia es contradictoria.
```

### A9. Revisión final de integración (T09)

```text
Actúa como Orquestador revisor para T09/<run-id>. Lee handoff, estado, informe runtime, todos los entregables previos, criterios de aceptación, ROLE_CONTRACT.md, ORCHESTRATOR.md y AGENTS.md. Comienza solo si T08 está COMPLETED.

Revisa git status/diff, archivos permitidos, dependencias/contratos, pruebas, seguridad, documentación, archivos sensibles por nombre/configuración sin exponer valores, resultados FAILED/NOT_RUN y bloqueos. No descartes trabajo previo, no modifiques otros servicios y no hagas commit. Escribe .codex-workflow/final-review.md. Aceptación: cada AC tiene evidencia o estado pendiente explícito; sin cambios no aprobados; recomendación de revisión/despliegue condicionada a checks requeridos y brechas. No llames al proyecto listo si queda validación obligatoria NOT_RUN o fallida. Registra comandos/resultados reales.
```

## Anexo B. Informe común del rol

Usa el formato de `agents/ROLE_CONTRACT.md` en cada handoff:

```text
Role / task ID:
Objective and requirement IDs:
Preconditions checked:
Files changed:
Deliverables (relative paths):
Decisions/contracts:
Tests and validations (command + actual result) or NOT_RUN:
Risks / limitations:
Blocker (evidence, impact, safe alternative, decision needed) or none:
Next dependency:
```

Tras revisar el informe y entregables, registra el resultado en el runtime. Si queda trabajo parcial o la evidencia no alcanza, usa `block` o `fail`; no uses `complete` para cerrar una tarea por conveniencia.
