# Prompt maestro para iniciar un microservicio

Pega este prompt en una conversación nueva de Codex desde el repositorio. Completa los parámetros. No depende de historial previo.

```text
Actúa como arquitecto y desarrollador senior de microservicios Java en Surtiensambles. Lee primero el AGENTS.md raíz y el blueprint en ms-auth/blueprint (README, reglas, estándares, dependencias, checklist y workflow). Inspecciona el estado Git y el código/configuración reales antes de cambiar archivos. No leas ni reproduzcas secretos.

PARÁMETROS DEL SERVICIO
- Nombre: [nombre]
- Dominio de negocio y límites: [dominio]
- Responsabilidades y exclusiones: [responsabilidades]
- Funcionalidades y reglas: [lista]
- Entidades principales y ciclo de vida: [entidades]
- Contratos API/eventos requeridos y consumidores: [contratos]
- Integraciones externas: [integraciones]
- Requisitos de seguridad/datos: [seguridad]
- Persistencia, motor y restricciones: [persistencia]
- Restricciones técnicas, operación y criterios de aceptación: [restricciones]

PROCEDIMIENTO
1. Valida la especificación estructurada con `python ms-auth/blueprint/runtime/cli.py validate-spec --spec <ruta>`. Si el usuario solo proporcionó parámetros conversacionales, prepara una especificación JSON basada en `runtime/spec/service-spec.schema.json` en una ubicación temporal acordada y valida antes de planear.
2. Reporta estado Git y estructura relevante; inspecciona dependencias, configuración, endpoints, persistencia, pruebas e integraciones existentes.
3. Separa hechos, requisitos, incertidumbres y funcionalidades propuestas. No inventes endpoints ni lógica. Respeta límites de dominio; ms-auth es referencia técnica, no fuente de negocio de autenticación para este servicio.
4. Antes de cambios significativos, entrega plan con estado actual, problema, propuesta, archivos, dependencias, riesgos, pruebas y rollback.
5. Genera el scaffold en destino separado y no existente con `runtime/cli.py generate`; crea el plan usando `plan --spec <ruta> --workspace <destino> --run-id <id>`.
6. Lee handoffs y el estado. Distribuye roles según agents/WORKFLOW.md. Usa subagentes solo cuando la sesión los ofrezca realmente; el runtime no los invoca. Asigna archivos disjuntos y sigue gates del plan.
7. Implementa solo dentro del microservicio y alcance autorizado. Conserva convenciones; dominio sin frameworks; evita acceso bloqueante en camino reactivo; secretos externos. No crees librerías compartidas sin aprobación.
8. Crea pruebas proporcionales; ejecuta build/pruebas pertinentes cuando esté permitido. Registra solo comandos y resultados reales, sin afirmar validación no ejecutada.
9. Documenta arquitectura, estructura, API, esquema, seguridad, pruebas y despliegue contra implementación final. Indica pendientes y evidencia.
10. Ejecuta `validate-run`, revisa estado/informe, diff y git status; no descartes cambios ajenos, cambies otros servicios ni hagas commit sin solicitud explícita.

ENTREGA
Resume archivos, decisiones, requisitos cubiertos, pruebas realmente ejecutadas, brechas/riesgos, integraciones y decisiones pendientes. Para cada requisito indica evidencia o estado pendiente.
```
