# Lista de verificación para un microservicio nuevo

- [ ] Acordar nombre, propósito, propietario del dominio, límites y exclusiones.
- [ ] Recoger requisitos funcionales/no funcionales, actores, reglas y criterios verificables.
- [ ] Inspeccionar estructura, herramientas, contratos e instrucciones del repositorio.
- [ ] Identificar datos, ciclo de vida, integridad, migraciones y estrategia de compatibilidad.
- [ ] Diseñar capas, puertos, adaptadores, dependencias y diagrama de contexto/secuencia.
- [ ] Definir API/eventos, autenticación, permisos, validación y errores con consumidores.
- [ ] Registrar decisiones, riesgos, dependencias y rollback antes de cambios significativos.
- [ ] Implementar slices pequeños: dominio → caso de uso/puerto → adaptadores → endpoint.
- [ ] Añadir migraciones nuevas y pruebas de dominio, integración, seguridad y contrato pertinentes.
- [ ] Configurar secretos externamente, logging seguro, health/observabilidad y resiliencia.
- [ ] Documentar build, Windows/WSL2, configuración, API, datos y limitaciones reales.
- [ ] Ejecutar pruebas/build solicitados, revisar resultados y diff, revisar `git status`.
- [ ] Verificar que no cambió otro microservicio ni se importó lógica de otro dominio.
- [ ] Entregar archivos afectados, decisiones, comandos/resultados, brechas y riesgos.

Aceptación: cada requisito tiene evidencia (implementación/prueba/documentación) o estado explícito pendiente; contratos y esquema coinciden con implementación; ningún secreto se expone; no se afirma validar algo que no se ejecutó.
