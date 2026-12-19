# Operación local de Surtiensambles

Manual central para el propietario del proyecto. La ubicación `docs/operacion-local/` sigue la gobernanza de `AGENTS.md` para decisiones y documentación transversales. Los documentos por componente siguen siendo las referencias de arquitectura, sesiones, pruebas y contratos.

Línea base `289dc48`, G3 `6b37ef2`, G4 con 189 pruebas satisfactorias. La plataforma se encuentra habilitada para el desarrollo del MVP. La preparación productiva requiere las actividades del manual 05.

| Orden | Manual |
| --- | --- |
| 01 | [Despliegue local manual](01_DESPLIEGUE_LOCAL_MANUAL.md) |
| 02 | [Administración de usuarios, roles y permisos](02_ADMINISTRACION_USUARIOS_ROLES_PERMISOS.md) |
| 03 | [Pruebas manuales con Postman y Angular](03_PRUEBAS_MANUALES_POSTMAN.md) |
| 04 | [Operación y mantenimiento](04_OPERACION_MANTENIMIENTO.md) |
| 05 | [Preparación para despliegue remoto](05_PREPARACION_DESPLIEGUE_REMOTO.md) |

**Recorrido inicial**. Prepare el entorno local persistente, levante los servicios, registre y verifique la cuenta inicial mediante Mailpit, ejecute el bootstrap DBA de una sola vez e importe la colección Postman. Use las cuentas sintéticas adicionales para pruebas que alteren permisos, contraseñas o sesiones.

El Compose de este directorio y los scripts de preparación encapsulan infraestructura exclusiva `surtiensambles-local`, con TTL humanos (300 segundos de acceso, siete días de refresh y 30 días de sesión absoluta). G4 conserva su proyecto, volumen y TTL de automatización. La infraestructura de negocio existente y sus datos deben tratarse por separado.

### Referencias existentes

- [G3 — Gateway, entornos, rutas y CORS](../../ms-gateway-em/docs/G3_ENTORNOS_Y_DESPLIEGUE.md).
- [G4 — evidencia E2E y regresión](../../front-embargos/docs/SECURITY_E2E_G4.md).
- [API de ms-auth](../../ms-auth/docs/API_REFERENCE.md), [RBAC](../../ms-auth/docs/RBAC.md), [sesiones](../../ms-auth/docs/SESSIONS_REFRESH_TOKENS.md), [MFA y correo](../../ms-auth/docs/mfa-email-verification.md), [contraseñas](../../ms-auth/docs/PASSWORD_MANAGEMENT.md).
- [Paquete original de pruebas de ms-auth](../../ms-auth/blueprint/testing/MANUAL_PRUEBAS_LOCALES.md), destinado a pruebas directas del microservicio.

La colección de este manual utiliza el Gateway y solicita variables locales; los archivos `.env.*`, `.secrets/`, respaldos y contextos de build locales están ignorados por Git. Las contraseñas se suministran manualmente. Los comandos de operación deben ejecutarse apuntando a los recursos `surti-local-*` indicados.

## Validación de los manuales — 2026-12-18

| Comprobación realizada | Evidencia |
| --- | --- |
| Preparación local | `preparar-entorno.sh` y `preparar-contextos.sh` terminaron con código 0; claves y configuración generadas sin mostrar secretos. Los contextos se limitaron a JAR y fuentes requeridos. |
| Compose y build de Java | `docker compose --profile full --profile web config --quiet` y construcción de imágenes `surtiensambles/ms-auth:local` y `surtiensambles/ms-gateway:local` desde JAR G4, código 0. PostgreSQL 17, Mailpit, auth y Gateway arrancaron, health Gateway UP. |
| Angular/Nginx | Build Docker real Node 20 Alpine y Nginx Alpine, código 0; `/` y `/app/dashboard` HTTP 200 (SPA fallback). El bundle conservó el aviso de 882,90 kB. |
| Bootstrap controlado | Registro de dos identidades sintéticas `doc.bootstrap@example.test` y `doc.reader@example.test` mediante API 201, Mailpit 202/confirmación 200, login 200. Antes de bootstrap catálogo 403; SQL rechazó identidad inexistente, provisionó seis permisos y rechazó repetición. Refresh del operador y catálogo 200. |
| RBAC y sesiones | Rol de consulta 201, permiso real consultado 200, duplicado 409, asociaciones 204, permisos efectivos 200, refresh 200 y consulta autorizada. Revocación 204, JWT anterior 200, refresh nuevo y consulta 403; perfil/sesiones 200 y logout 204; refresh revocado 401. Password y tokens de prueba generados y conservados únicamente en memoria durante comprobación. |
| Respaldo/restauración | `pg_dump -Fc`, checksum SHA-256 verificado y `pg_restore` en base adicional `surti_restore_20261218_194003`, código 0; historial Flyway con seis migraciones exitosas. |
| Base manual disponible | Se preservó la base de validación como `surti_validation_20261218_194026`, exclusivamente dentro del volumen nuevo de este laboratorio. Se creó `surtiensambles_local` vacía y se aplicó Flyway: **0 usuarios, 0 roles, 6 migraciones**. `wcuervo` y el correo proporcionado no se usaron en la ejecución sintética. El propietario puede ejecutar el registro y bootstrap del manual 02. |
| Postman v2.1 | Colección válida contra el esquema oficial Draft-04 [Postman v2.1](https://schema.postman.com/json/collection/v2.1.0/collection.json); importación por Postman Collection SDK 4.4.0 y entorno de 39 variables. 54 solicitudes, 14 carpetas, 105 scripts JavaScript con sintaxis verificada. Newman 6.2.3 contra Gateway local, carpeta 00: 3 solicitudes, 5/5 aserciones, código 0. Health 200 UP, preflight 200, login vacío 400. Newman y validador se instalaron únicamente en `.local-backup` ignorado, sin cambiar dependencias del repositorio. |
| Comandos y vínculos | Se resolvieron 45 enlaces locales y se verificaron mediante analizadores 19 bloques PowerShell y 28 Bash, más los scripts de preparación. `curl.exe` confirmó health UP, login inválido 400 y perfil 401. |

La prueba de integración sintética se ejecutó por solicitudes HTTP reales y SQL del script de bootstrap documentado, independientemente de las pruebas G4. La carpeta 00 de Postman se ejecutó mediante Newman; los restantes flujos se verificaron contra código y, donde se indica, mediante HTTP real, no se ejecutó la colección completa. No se importaron archivos en una cuenta cloud ni se ejecutaron acciones sobre la base PostgreSQL existente del usuario. La modalidad `docker run` individual y los pasos de Run/Debug IntelliJ se documentaron y revisaron; la infraestructura de esta ejecución se inició mediante Compose. MFA y navegación Chrome tienen evidencia E2E previa en G4, y en esta fase se validó también entrega de verificación real en Mailpit y el servidor Nginx. La guía de despliegue remoto es preliminar y permanece sin ejecutar.
