# Funcionalidades y estado observado

Estados describen presencia de código, no validación de producción. “Parcial” indica una ruta implementada con dependencia, límite o evidencia insuficiente. Evidencia: controladores, servicios/casos de uso, adaptadores, migraciones V1–V5 y pruebas bajo `src/test`.

| Capacidad | Estado | Evidencia / limitación |
|---|---|---|
| Usuarios / identidad | Implementada (base) | Registro, perfil, actualización y baja lógica/estado; usuario y credencial separados en V1. Cobertura de API integral no verificada. |
| Credenciales / BCrypt | Implementada | `BCryptPasswordHasher`, V1 crea `credential` y puede migrar hashes BCrypt heredados; pruebas unitarias presentes. |
| Roles y permisos (RBAC) | Implementada (base) | CRUD/desactivación, asignaciones y permisos efectivos; V2 y `RbacServiceTest`. |
| Autenticación | Implementada (base) | Login y validación JWT, filtros y pruebas `LoginUseCaseTest`, `JwtServiceTest`. |
| JWT RS256 | Implementada | `JwtService`; issuer/audience, firma, expiración, permisos y validación de claves. Claves/rotación operativa no automatizadas. |
| Sesiones / refresh | Implementada (base) | listar/revocar sesiones, logout, refresh; V3, servicio y prueba. No asumir garantía ante toda carrera concurrente sin más tests. |
| Recuperación y cambio de contraseña | Parcial | Casos y V4 existen; `UnavailablePasswordResetNotificationAdapter` devuelve error. La notificación efectiva está deshabilitada/no disponible por defecto. |
| MFA OTP por correo | Parcial / opcional | `MFA_ENABLED=false` por defecto; challenge, límites y V5; SMTP requiere configuración. SMS no está implementado. |
| Verificación de correo | Parcial | endpoints, token digest, V5 y adapter SMTP; activación depende de configuración mail. |
| Notificaciones | Parcial | SMTP para MFA/verificación; adaptador de recuperación no disponible; entrega externa no demostrada. |
| Auditoría | Parcial | `Slf4jAuditAdapter` registra eventos estructurados; no se encontró almacenamiento durable ni API de auditoría. |
| Bloqueo por intentos / rate limit | No verificada | No se identificó un flujo persistente de bloqueo/rate-limit en el alcance inspeccionado. |

No se ejecutaron pruebas durante esta tarea. Ver `API_REFERENCE.md` y `TESTING.md` para límites concretos.
