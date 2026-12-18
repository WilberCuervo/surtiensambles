# Pruebas

## Inventario

El proyecto incluye JUnit/Spring Boot Test, Reactor Test y Spring Security Test. Hay pruebas de dominio, casos de uso (login, sesiones, RBAC, recuperación/cambio, MFA, email verification), BCrypt, crypto refresh, JWT, mappers, handler de excepciones, SMTP, arquitectura y tres clases de integración PostgreSQL. La suite HTTP cubre contratos de autenticación y autorización; todavía quedan endpoints y operaciones de integración sin cobertura exhaustiva.

## Ejecución en Windows

```powershell
cd C:\proyectos\gitproyectos\surtiensambles\ms-auth
.\mvnw.cmd test
```

También se puede usar `mvn test` si Maven está instalado. Ejecutar pruebas unitarias selectivas con `.\mvnw.cmd -Dtest=JwtServiceTest test`.

## PostgreSQL y cobertura

Las tres clases de integración PostgreSQL se activan con `MSAUTH_PG_IT=true`. Usar exclusivamente una base descartable PostgreSQL 17, con `DB_HOST`, `DB_PORT`, `DB_NAME`, `DB_USER` y `DB_PASSWORD` inyectados al proceso de prueba. `PostgresAuthHttpIntegrationTest` exige además un nombre de base con prefijo `auth_r_it_` y desactiva baseline-on-migrate para aplicar V1–V6 desde una base vacía. Genera claves JWT de prueba y simula JavaMailSender, sin correos reales. Las dos clases históricas utilizan esquemas temporales generados; nunca apuntar estas pruebas a datos del usuario.

## Resultados AUTH-R — 2026-12-18

Java 21.0.10 y Maven Wrapper 3.9.16, repositorio de dependencias local y modo offline. WSL Ubuntu permitió utilizar la imagen local `postgres:17` en un contenedor exclusivo de pruebas, con puerto 55432 y credenciales efímeras. El contenedor existente `postgres_auth` en 5432 se preservó. No se leyó el `.env` del servicio.

| Ejecución | Salida | Resultado |
| --- | ---: | --- |
| `MSAUTH_PG_IT=false`, `mvnw.cmd -o -Dmaven.repo.local=<repo> test` | 1 | 96 casos: 89 satisfactorios, 2 fallos, 2 errores, 3 omitidos. |
| `MSAUTH_PG_IT=true`, `mvnw.cmd -o -Dmaven.repo.local=<repo> -Dtest=PostgresAuthHttpIntegrationTest test` | 1 | Primer arranque bloqueado por el health contributor SMTP del contexto de pruebas; se desactivó únicamente esa comprobación en el test con JavaMailSender mock. |
| Mismo comando selectivo, después del ajuste del contexto | 1 | V1–V6 aplicadas; 5 fallos que revelaron sesiones/refresh sin inserción efectiva. |
| Mismo comando selectivo, tras inserciones explícitas | 1 | 4 satisfactorios y 1 fallo de precisión nanosegundo/microsegundo; se alineó la expiración inicial a la precisión PostgreSQL. |
| `MSAUTH_PG_IT=true`, `mvnw.cmd -o -Dmaven.repo.local=<repo> clean test` | 0 | 106 satisfactorios, 0 fallos, 0 errores, 0 omitidos. BUILD SUCCESS. |
| `mvnw.cmd -o -Dmaven.repo.local=<repo> -DskipTests package` | 0 | JAR Spring Boot empaquetado. BUILD SUCCESS. |
| `docker compose --env-file /dev/null -f docker-compose.yml config --quiet` con variables ficticias | 0 | Sintaxis Compose válida; sin arrancar el despliegue de negocio. |

La última ejecución utilizó una base vacía `auth_r_it_cert_20261218` exclusivamente dentro del contenedor de pruebas. Flyway aplicó las seis migraciones a public. La suite ejecutó 98 casos de dominio, aplicación, seguridad e infraestructura sin PostgreSQL real y 8 casos opt-in con PostgreSQL real (2 V5, 1 concurrencia SQL y 5 HTTP/R2DBC). Los nuevos casos de integración validaron registro/verificación, MFA, JWT RS256 y permisos efectivos actualizados tras refresh, perfil, logout con propiedad, expiraciones, detección de reutilización, aislamiento entre sesiones/usuarios y rollback ante colisión del digest. La concurrencia HTTP produjo un 200 y un 401 con revocación de la familia persistida. El test JDBC valida también la serialización por bloqueo de fila en el motor real. Al finalizar se detuvo solamente el contenedor de pruebas, conservando sus datos; `postgres_auth` continuó en ejecución.

Las causas de los fallos de correo fueron invocación anticipada de auditoría de éxito, mocks sin retorno para dirección desconocida, stubs compartidos no utilizados y excepción SMTP deshabilitado sin normalizar. Se corrigieron sin relajar las expectativas. Se añadió cobertura de ausencia de envío ante persistencia fallida, reenvío MFA fallido, ejecución bloqueante fuera del event loop y contrato de desafío MFA. La preparación de plantillas y llamadas JavaMail ocurre en boundedElastic. La verificación de correo y OTP se ejercitó con el adaptador SMTP real y un proveedor mock.

Brechas pendientes al cierre de AUTH-R: entrega SMTP a destinatarios reales, adaptador operativo de recuperación de contraseña, pruebas end-to-end con Gateway/frontend, variantes de esquemas históricos, restauración, rotación de claves y carga/rate limiting. No hay reporte de cobertura verificado.

## Regresión G4 — 2026-12-18

`node e2e/lab.mjs regression-auth` desde `front-embargos` creó una base dedicada `auth_r_it_g4_<identificador>` en PostgreSQL 17 del laboratorio G4 y ejecutó `mvnw.cmd test` con JDK 21.0.10 y `MSAUTH_PG_IT=true`. Resultado **BUILD SUCCESS**, código 0, 106 pruebas satisfactorias, 0 fallos, 0 errores y 0 omitidas, incluidos los ocho casos PostgreSQL reales. La aplicación del navegador usa una base distinta dentro del mismo proyecto aislado. El procedimiento y evidencia HTTP vía Gateway están en [SECURITY_E2E_G4.md](../../front-embargos/docs/SECURITY_E2E_G4.md).
