# Contrato común para roles del workflow

Este archivo es la fuente de verdad para informe, seguridad de cambios, transiciones y bloqueos. Cada perfil añade límites específicos; en discrepancias prevalece `AGENTS.md` aplicable y luego este contrato.

## Entradas y precondiciones

Cada tarea recibe especificación validada, plan/estado, requisitos aceptados, blueprint y contratos previos. El rol revisa `git status`, archivos existentes e instrucciones relevantes. Solo comienza en `READY`; el runtime vuelve a comprobar dependencias al ejecutar `start`.

## Límites comunes

Modificar exclusivamente rutas asignadas en el plan y perfil. No solapar escritores de un archivo; no sobrescribir trabajo previo; no ampliar dominio/API sin aprobación; no cambiar otros microservicios. Reglas generales: `../ARCHITECTURE_RULES.md` y `../CODING_STANDARDS.md`.

## Entregables y pruebas

Entregables son rutas relativas al proyecto destino. Un informe no sustituye código o pruebas requeridas. Ejecutar validaciones pertinentes cuando estén autorizadas/disponibles; incluir comando y resultado. Si no se ejecutan, marcar `NOT_RUN`. El runtime marca `COMPLETED` solo si existen los entregables y el operador declara `PASSED`.

## Estados y transiciones

`PENDING` → `READY` si dependencias completas; `PENDING` → `BLOCKED` si esperan dependencias; `BLOCKED` → `READY` al resolver dependencias y desbloquear; `READY` → `IN_PROGRESS` o `BLOCKED`; `IN_PROGRESS` → `COMPLETED`, `FAILED` o `BLOCKED`; `FAILED` → `READY` con reintento si dependencias completas. `COMPLETED` es terminal; cambios posteriores requieren nueva revisión/tarea.

Secuencia: `start`, trabajo real, revisar entregables y pruebas, luego `complete --validation PASSED`, `fail` o `block`. `PASSED` es afirmación del operador respaldada por evidencia; el script no infiere ejecución de un agente.

Archivos prohibidos por defecto: `.env`, claves/credenciales, datos reales, bases/volúmenes, `target/`, cachés/logs, migraciones ya aplicadas, rutas fuera del servicio y cambios de contrato no aprobados. No copiar ms-auth como dominio genérico.

## Informe estandarizado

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

Declarar bloqueo cuando falta requisito/decisión, dependencia, acceso seguro o evidencia. Indicar evidencia reproducible, impacto, alternativa segura y responsable de decisión. No inventar salida ni cerrar una tarea para ocultarlo.
