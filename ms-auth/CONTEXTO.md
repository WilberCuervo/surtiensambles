# Contexto de `ms-auth`

Este es el punto de entrada para retomar trabajo en `ms-auth`. Cuando se solicite el contexto del microservicio, leer primero este archivo y después las fuentes indicadas abajo. El código y la configuración actuales son la autoridad; confirmar en ellos cualquier detalle que pueda haber cambiado.

## Responsabilidad y límites

`ms-auth` es el servicio de identidad, autenticación y autorización de Surtiensambles. El `AGENTS.md` local establece como arquitectura objetivo que sea el único servicio dueño de usuarios, credenciales, autenticación, autorización/RBAC, JWT, sesiones, refresh tokens, gestión de contraseñas, MFA y protección de cuentas. Las referencias técnicas externas no son fuentes para copiar lógica o contratos. No trasladar roles, entidades, procesos ni reglas de dominios ajenos; toda capacidad debe justificarse con requisitos explícitos de Surtiensambles.

Antes de cambiar requisitos o código de seguridad, revisar las decisiones y restricciones completas en [AGENTS.md](AGENTS.md). Para cambios significativos, seguir su requisito de plan previo.

## Implementación observada

- Java 21, Spring Boot 3.5.14, WebFlux/Reactor, Spring Security, R2DBC y PostgreSQL. Flyway ejecuta migraciones SQL mediante JDBC al arrancar. JWT usa JJWT; la configuración documenta claves RSA y RS256.
- Estilo hexagonal: `domain/` contiene modelos, valores y excepciones; `application/port/{in,out}` define contratos y `application/service` / `application/usecase` implementan casos de aplicación; `infrastructure/` contiene configuración, adaptadores de persistencia/contraseñas/notificación, controladores WebFlux, DTO y seguridad.
- Los controladores principales están en `infrastructure/entrypoints/reactiveweb/controller`: auth, usuarios propios, contraseñas, roles, permisos y asignación de autorización. Revisar los mappings y `@PreAuthorize` reales antes de responder sobre rutas o permisos.
- Persistencia PostgreSQL/R2DBC en `infrastructure/drivenadapters/postgres`, con entidades, mappers, repositorios reactivos y adaptadores de puertos.
- Migraciones presentes: `src/main/resources/db/migration/V1` a `V6`. Cubren identidad/credenciales, RBAC, sesiones/refresh tokens, recuperación de contraseña, MFA/verificación de correo y protección de autenticación. Inspeccionar SQL y pruebas antes de describir compatibilidad o garantías de concurrencia.
- Hay pruebas unitarias/de aplicación y algunas de infraestructura en `src/test/java`. Su presencia no prueba que el build o los flujos completos pasen; ejecutar las pruebas pertinentes si el usuario pide validar o si el cambio lo requiere.

## Estado funcional y límites que requieren atención

El árbol contiene flujos de registro/login, emisión y renovación de sesión, logout, perfil, gestión de usuario, RBAC, cambio/recuperación de contraseña, MFA y verificación de correo. La documentación técnica existente clasifica varias entregas como parciales: recuperación no tiene entrega operativa porque existe un adaptador de notificación no disponible; MFA y correo dependen de configuración de mail y MFA está deshabilitado por defecto; SMS no está implementado. Verificar las clases/configuración actuales antes de asumir que estas limitaciones siguen iguales.

Las variables JWT y de base de datos se suministran por entorno; no leer ni divulgar `ms-auth/.env`. Evitar afirmar garantías de revocación inmediata de JWT, rotación atómica, protección anti-fuerza-bruta o despliegue funcional sin localizar implementación y pruebas que las confirmen.

## Mapa de documentación: qué leer

1. [AGENTS.md](AGENTS.md): reglas, decisiones de arquitectura, seguridad y proceso obligatorio.
2. [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md) y [docs/PROJECT_STRUCTURE.md](docs/PROJECT_STRUCTURE.md): capas y paquetes.
3. [docs/FUNCTIONALITIES.md](docs/FUNCTIONALITIES.md), [docs/API_REFERENCE.md](docs/API_REFERENCE.md) y [docs/AUTHENTICATION_AND_AUTHORIZATION.md](docs/AUTHENTICATION_AND_AUTHORIZATION.md): alcance y contratos observados; cotejar siempre con controllers y servicios.
4. [docs/DATABASE.md](docs/DATABASE.md), [docs/DATABASE_OPERATIONS.md](docs/DATABASE_OPERATIONS.md) y `src/main/resources/db/migration/`: esquema y evolución.
5. [docs/SECURITY.md](docs/SECURITY.md), [docs/SESSIONS_REFRESH_TOKENS.md](docs/SESSIONS_REFRESH_TOKENS.md), [docs/PASSWORD_MANAGEMENT.md](docs/PASSWORD_MANAGEMENT.md), [docs/account-protection.md](docs/account-protection.md) y [docs/mfa-email-verification.md](docs/mfa-email-verification.md): controles y limitaciones por capacidad.
6. [docs/TESTING.md](docs/TESTING.md), [docs/DEPLOYMENT.md](docs/DEPLOYMENT.md), `pom.xml`, `application*.yaml`, `Dockerfile` y `docker-compose.yml`: validación y operación.
7. `blueprint/`: pautas y herramientas reutilizables para otros microservicios; es referencia de proceso/arquitectura, no un contrato de `ms-auth` ni autorización para copiar su dominio.

## Notas de trabajo

- Al iniciar una tarea, revisar `git status` y preservar cambios preexistentes. En la inspección que originó este contexto, el árbol ya tenía cambios staged, unstaged y archivos no rastreados en varias partes del repo, incluido `ms-auth`; no asumir que esos cambios pertenecen a la tarea nueva ni descartarlos.
- Hay documentación previa extensa, pero algunas páginas pueden no reflejar V6 o el código más reciente. Resolver discrepancias desde migraciones, configuración, controladores, adaptadores y pruebas; después actualizar la página temática y este índice si cambió el mapa.
- Para ejecutar pruebas en Windows, el proyecto indica `.\mvnw.cmd test` desde `ms-auth`; comprobar primero sus prerrequisitos y el aislamiento de PostgreSQL para pruebas de integración.
