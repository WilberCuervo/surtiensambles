# Coordinación de agentes documentados

El contrato común de entradas, precondiciones, entregables, estados, pruebas, bloqueos e informe es [ROLE_CONTRACT.md](ROLE_CONTRACT.md). Los perfiles de rol definen solo sus límites particulares. El runtime ejecutable se describe en `../runtime/README.md`; mantiene el estado y produce handoffs, pero no ejecuta automáticamente IA.

## Secuencia

1. **Requisito y análisis — Orquestador:** requisitos, límites, estado Git, dependencias, ambigüedades.
2. **Diseño — Arquitectura:** dominio, decisiones, diagramas, riesgos.
3. **Contratos — Arquitectura + Backend + Database + Security:** API/eventos, puertos, modelo y permisos aprobados antes de implementar.
4. **Implementación — Backend y Database:** slices coordinados con contratos estables; el backend puede trabajar en dominio/aplicación mientras Database prepara migración si no editan archivos compartidos.
5. **Seguridad — Security:** revisión paralela de diseño; revisión de implementación secuencial antes de aceptar.
6. **Pruebas — Testing:** diseño temprano paralelo; integración/aceptación tras componentes disponibles.
7. **Revisión — Orquestador + roles afectados:** arquitectura, diff, seguridad, datos y criterios.
8. **Documentación — Documentation:** actualizar después de contratos y comportamiento final; preparación puede ir en paralelo como borrador marcado.
9. **Entrega — Orquestador:** consolidar resultados, pruebas realmente ejecutadas, brechas y archivos.

## Paralelismo y conflictos

Pueden concurrir tareas con archivos disjuntos y contratos congelados (por ejemplo documentación inicial + revisión de pruebas existentes, o diseño de tests + implementación). Migraciones/entidades/adaptadores que comparten modelo, API/DTO/controller, cambios de security config y merge requieren coordinación secuencial. Un solo responsable escribe cada archivo a la vez. Si Codex no ofrece agentes independientes, el orquestador ejecuta roles por turnos y conserva sus informes; estos documentos no conceden capacidades automáticas.

Al conflicto: pausar integración, presentar opciones, impacto y evidencia al arquitecto/orquestador; si cambia requisito, pedir decisión al responsable del producto. Nunca resolver descartando cambios ajenos.

## Entrega estandarizada

```text
Rol / responsable:
Objetivo y requisito:
Archivos modificados:
Contratos/decisiones:
Validación ejecutada (comando + resultado) o no ejecutada:
Riesgos / limitaciones:
Bloqueo y decisión requerida:
Siguiente dependencia:
```

Bloqueos: describir impedimento, evidencia, impacto, alternativa segura y decisión necesaria. No ocultar trabajo parcial.

## Revisión previa a integrar

1. Confirmar alcance, propietario y ausencia de cambios no autorizados.
2. Revisar contratos contra implementación/consumidores disponibles.
3. Comprobar dependencias, dominio libre de frameworks, reactive path y secreto/logging.
4. Revisar migración, compatibilidad, constraints, transacción y pruebas de persistencia.
5. Ejecutar pruebas/build acordados, registrar salida real y revisar fallos.
6. Revisar diff y estado Git; actualizar documentos y vincular requisitos con evidencia.
7. Integrar solo archivos compatibles; informar lo pendiente.
