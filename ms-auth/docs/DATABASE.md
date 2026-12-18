# Persistencia y esquema

## Tecnología

Spring Data R2DBC/reactive PostgreSQL para peticiones. Flyway se conecta vía JDBC al mismo PostgreSQL en el arranque (`spring.flyway.*`). `baseline-on-migrate=true`, baseline version `0`; la estrategia debe validarse con bases existentes antes de cualquier despliegue.

## Migraciones presentes

| Versión | Contenido principal |
|---|---|
| V1 | `usuario`, `credential`; normaliza y limita unicidad username/email; migra solo hashes BCrypt legacy y elimina columnas antiguas `password`/`activo` cuando aplican. |
| V2 | `rol`, `permiso`, `usuario_rol`, `rol_permiso`; códigos únicos/normalizados y relaciones RESTRICT. |
| V3 | `auth_session`, `auth_refresh_token`; estados, expiración, revocación, familia y reemplazo de token. |
| V4 | `password_reset_token`; digest, usuario y consumo/expiración. |
| V5 | `auth_mfa_challenge`, `email_verification_token`; digest, expiración, contadores y consumo. |

Relaciones: usuario–credencial 1:1; usuario–rol N:M; rol–permiso N:M; usuario–sesiones 1:N; sesión–refresh token 1:N; usuario–tokens de recuperación/MFA/verificación 1:N. FKs usan en general `ON DELETE RESTRICT`; hay índices parciales para expiración/estado y claves únicas de relaciones.

## Evolución y transacciones

Migraciones SQL están versionadas e incluyen bloques de compatibilidad/validación del esquema anterior. No editar migraciones ya aplicadas; añadir la siguiente versión, comprobar datos heredados, constraints e índices, y probar sobre PostgreSQL representativo. `R2dbcTransactionRunner` implementa el puerto de transacción reactiva; el código usa operaciones condicionales para consumir desafíos/token. La corrección bajo concurrencia requiere pruebas de integración.

No se detectó una imagen/configuración de Testcontainers en `pom.xml`; `PostgresV5IntegrationTest` es prueba de integración existente y sus prerrequisitos deben confirmarse en el test. No se afirmó que se haya ejecutado.
