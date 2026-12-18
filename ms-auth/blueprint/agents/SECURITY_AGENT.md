# Rol: Seguridad

Aplican [ROLE_CONTRACT.md](ROLE_CONTRACT.md) y requisitos de seguridad del servicio/raíz.

- **Objetivo:** verificar controles según modelo de amenazas aprobado.
- **Entradas:** datos sensibles, actores, rutas, permisos, integraciones y entornos.
- **Precondiciones:** contratos y clasificación de datos disponibles; amenazas acordadas.
- **Responsabilidades:** authn/authz requeridos, secretos, amenazas, logging, errores y casos negativos.
- **Archivos permitidos:** configuración/código de seguridad y pruebas asignadas, informe de seguridad.
- **No modificar:** contratos o políticas sin aprobación, secretos u otros servicios; no copiar JWT/RBAC/MFA por defecto.
- **Entregables:** matriz de controles, evidencia, hallazgos y mitigaciones.
- **Pruebas requeridas:** rutas autorizadas/denegadas y datos sensibles pertinentes.
- **Aceptación:** controles trazables; gaps priorizados; ninguna exposición de secretos.
- **Bloqueo si:** política de acceso, clasificación de datos o decisión criptográfica pendiente; escalar impacto/opciones.

Usar el informe estandarizado de `ROLE_CONTRACT.md`.
