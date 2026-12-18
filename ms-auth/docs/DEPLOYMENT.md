# Desarrollo y despliegue

## Requisitos

Java 21, Maven (wrapper si está presente) y PostgreSQL. Mantener desarrollo Java en Windows; ejecutar PostgreSQL/Docker/Docker Compose desde WSL2 Ubuntu, según la guía raíz.

## Configuración

Variables observadas: `DB_HOST`, `DB_PORT`, `DB_NAME`, `DB_USER`, `DB_PASSWORD`; `JWT_ISSUER`, `JWT_AUDIENCE`, `JWT_ALGORITHM=RS256`, `JWT_ACCESS_TTL_SECONDS` (1–900), `JWT_PRIVATE_KEY_BASE64`, `JWT_PUBLIC_KEY_BASE64`; `SESSION_ABSOLUTE_TTL_DAYS`, `SESSION_REFRESH_TOKEN_TTL_DAYS`. Opcionales: `MAIL_HOST`, `MAIL_PORT`, `MAIL_USERNAME`, `MAIL_PASSWORD`, `MAIL_SMTP_AUTH`, `MAIL_STARTTLS`, `MAIL_SSL`, `MAIL_FROM`, `MAIL_ENABLED`, `EMAIL_VERIFICATION_BASE_URL`, `EMAIL_VERIFICATION_TTL_SECONDS`, `MFA_ENABLED`, `OTP_PEPPER`, `MFA_OTP_TTL_SECONDS`, `MFA_MAX_ATTEMPTS`, `MFA_MAX_RESENDS`.

Los nombres son configuraciones, no valores. No documentar ni leer secretos reales. `MAIL_ENABLED=false` y `MFA_ENABLED=false` por defecto. Recuperación necesita adapter de entrega implementado/configurado.

## Windows + WSL2

Desde Windows compilar/ejecutar Java con `mvn test` o `mvn spring-boot:run` dentro de `ms-auth`; conectar a host PostgreSQL accesible desde Windows. Desde Ubuntu/WSL2 iniciar infraestructura con `docker compose up -d postgres` o desplegar el stack completo después de configurar variables seguras localmente. El compose publica 5432 y aplicación 8081.

El Dockerfile espera que `target/*.jar` ya exista. Ejecutar `mvn package` en Windows antes de construir imagen en el entorno con Docker y verificar la ruta compartida/montada. Compose espera imagen `ms-auth:1.0`; no declara build. La migración Flyway corre al inicio usando JDBC.

## Validaciones / fallos

Verificar disponibilidad PostgreSQL, conectividad desde servicio, credenciales inyectadas, configuración JWT/keypair válida y logs de migración. No establecer valores secretos en shell history. Si falla Flyway, revisar la tabla de historial y estado real antes de editar; nunca borrar volumen de datos para “arreglar” despliegue. Si SMTP falla, MFA/verificación no entregan correo; recuperación no está disponible con adapter placeholder.
