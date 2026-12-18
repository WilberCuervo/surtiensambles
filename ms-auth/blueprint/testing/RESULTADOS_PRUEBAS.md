# Resultados del laboratorio de `ms-auth`

## Estado inicial real

Fecha de ejecución: 2026-10-27. Comando ejecutado desde `ms-auth`:

```powershell
.\mvnw.cmd test
```

Resultado inicial antes de añadir casos al laboratorio: **BUILD FAILURE**. Surefire reportó 93 pruebas, 2 fallidas, 2 con error y 2 omitidas; 87 pasaron.

| Clase/caso | Resultado | Evidencia observada |
|---|---|---|
| `VerifyEmailUseCaseTest.failedDeliveryIsAuditedAndDoesNotExposeOrReturnTheToken` | Fallida | El caso esperaba que no se invocara `EMAIL_VERIFICATION_REQUESTED`, pero el código invocó auditoría con `userId=1` antes/además del fallo de entrega. Revisar expectativa contra `VerifyEmailUseCase.request` y corregir en tarea separada. |
| `VerifyEmailUseCaseTest.knownAndUnknownRequestBothCompleteWithoutReturningIdentity` | Error | NPE: el mock de `UsuarioRepository.findByEmail` devuelve null durante `request`; el test no configuró retorno reactivo para ambos emails. |
| `VerifyEmailUseCaseTest.invalidExpiredOrPreviouslyConsumedTokenReturnsFalse` | Error | `UnnecessaryStubbingException` por stub compartido no usado en este caso. |
| `SmtpNotificationAdapterTest.disabledMailFailsClosedWithoutCallingProvider` | Fallida | Espera `NotificationDeliveryException`, pero mail deshabilitado retorna `IllegalStateException("Email delivery is not configured")` antes del tramo normalizado. Revisar contrato/expectativa; no se modificó producción. |
| `PostgresV5IntegrationTest` | 2 omitidas | Requiere opt-in `MSAUTH_PG_IT=true` y PostgreSQL 17 dedicado. No se verificó DB, migraciones ni persistencia en vivo en esta ejecución. |
| `MsAuthApplicationTests` | 4 pasaron | Contexto Spring inicia en tests, 8 repositorios R2DBC se descubren, Actuator expone 1 endpoint; hay pruebas WebTestClient para auth, protección de rutas, JWT/autoridades y password/recovery. Usa servicios mock y `spring.flyway.enabled=false`: no prueba DB real. |

Warnings observados: Mockito se adjunta dinámicamente como Java agent; el test SMTP de timeout emite un `InterruptedException`/`onErrorDropped` por su `Thread.sleep` simulado. No implica por sí solo un bloqueo en la ruta productiva.

## Reejecución después de añadir pruebas

Se añadieron dos casos HTTP y una prueba opt-in de concurrencia, y se volvió a ejecutar `.\mvnw.cmd test`:

- Resultado: **BUILD FAILURE**, 96 pruebas; 2 fallidas, 2 con error y 3 omitidas; 89 pasaron.
- Las 4 fallas/errores son los mismos casos preexistentes descritos arriba.
- Las 3 omitidas corresponden a `PostgresV5IntegrationTest` (2) y `PostgresRefreshRotationConcurrencyTest` (1), porque `MSAUTH_PG_IT` no está habilitado.
- `.\mvnw.cmd -Dtest=MsAuthApplicationTests test` pasó: 6 pruebas, 0 fallas/errores. Incluye invalid Bearer, DTO inválido y comprobación de que Actuator exige autenticación.
- `PostgresRefreshRotationConcurrencyTest` compila, pero sigue pendiente de ejecutar sobre PostgreSQL 17 dedicado. Comprueba semántica de row-lock/consume/revoke con SQL PostgreSQL equivalente al repositorio; **no** invoca la cadena completa WebFlux/R2DBC de `SessionService`.

Se validó sintaxis JSON con `ConvertFrom-Json`: colección válida con 57 solicitudes en 7 carpetas y entorno válido con 22 variables. PowerShell parseó el `.ps1` y Git Bash aceptó el `.sh` con `bash -n`. `docker` y `psql` no se encontraron en PATH. No se inició servicio ni DB y no se ejecutaron llamadas Postman.

## Inspección de reactividad

- Búsqueda en `src/main/java`: cero usos de `.block()`, `.blockFirst()`, `.blockLast()` o `Thread.sleep()`.
- BCrypt, verificación de BCrypt y envío SMTP se ejecutan en `Schedulers.boundedElastic`, evitando el event loop.
- Persistencia de request usa Spring Data R2DBC / `DatabaseClient`; transacciones mediante `R2dbcTransactionRunner`.
- Flyway usa JDBC solo durante el arranque.
- `JwtService.verify` envuelve verificación criptográfica síncrona en `Mono.fromCallable` sin scheduler dedicado. Es CPU, no se ha observado I/O bloqueante; medir bajo carga antes de cambiar.
- Hay `StepVerifier` en casos de uso, JWT, sesión, MFA, RBAC y adaptadores, y `WebTestClient` en `MsAuthApplicationTests`. No se encontró BlockHound ni prueba del event loop en tiempo de ejecución.
- La prueba concurrente agregada valida las sentencias PostgreSQL en schema aislado, no el adaptador R2DBC real; `SessionServiceTest` simula los puertos y solo verifica la secuencia declarada.

## Validación del paquete de pruebas

JSON parseado correctamente; 57 requests en 7 carpetas y 22 variables, incluidas credenciales de laboratorio vacías y valores de access/refresh/session/role/permission guardados con scripts Postman. Las rutas se derivaron de mappings observados en controllers y permisos en `SecurityConfig`/`@PreAuthorize`. El parser de PowerShell aceptó el script `.ps1` y `bash -n` terminó correctamente con Git Bash. No se probó la importación visual en Postman porque no se abrió la aplicación. No se arrancó PostgreSQL ni el servicio local.

## Ejecuciones manuales

| Fecha/hora | Fase/caso | Status HTTP | Código/mensaje seguro | Persistencia observada | Estado |
|---|---|---|---|---|---|
| — | Ninguna llamada manual ejecutada todavía | — | — | — | Pendiente |

### Ejecución local del laboratorio — 2026-10-30

Comando ejecutado desde `ms-auth` con Java 21.0.10 y Maven Wrapper 3.9.16:

```powershell
.\mvnw.cmd test
```

Resultado: **BUILD FAILURE**, 96 pruebas; 2 fallidas, 2 con error y 3 omitidas; 89 pasaron. Las cuatro fallas/errores son las mismas ya registradas en la línea base: tres casos de `VerifyEmailUseCaseTest` (expectativa de auditoría, retorno `null` del mock para `findByEmail` y `UnnecessaryStubbingException`) y `SmtpNotificationAdapterTest.disabledMailFailsClosedWithoutCallingProvider` (espera `NotificationDeliveryException`, recibe `IllegalStateException`). `MsAuthApplicationTests`: 6 pasaron, 0 fallas/errores. `PostgresV5IntegrationTest`: 2 omitidas; `PostgresRefreshRotationConcurrencyTest`: 1 omitida. El contexto Spring inició y descubrió 8 interfaces de repositorio R2DBC; esto no valida una conexión PostgreSQL real ni las migraciones.

La ejecución automatizada no alteró fuentes ni configuraciones. Se observó la advertencia de Mockito por auto-adjuntar el agente Java y el test SMTP de timeout produjo `onErrorDropped`/`InterruptedException`, ya señalado en la línea base.

**Laboratorio HTTP/DB no ejecutado:** `docker`/`docker.exe` y `psql` no están disponibles en PATH y `wsl.exe --list --quiet` no mostró distribuciones instaladas. Por tanto no se inició Compose, no se arrancó la aplicación, no se ejecutó Flyway sobre una DB local, no hubo llamadas HTTP ni comprobaciones de persistencia. No se inspeccionó ni usó el contenido de `ms-auth/.env`. No se hicieron registros de usuarios, cambios de datos ni aprovisionamientos.

| Fecha/hora local | Fase/caso | Status HTTP | Código/mensaje seguro | Persistencia observada | Estado |
|---|---|---|---|---|---|
| 2026-10-30 10:02 -05:00 | `mvnw test` (suite automatizada) | N/A | BUILD FAILURE; 2 fallas y 2 errores preexistentes | Sin PostgreSQL real; 3 pruebas opt-in omitidas | Ejecutado; fallido por defectos de prueba documentados |
| 2026-10-30 | Pruebas HTTP y persistencia manuales | — | No ejecutadas: Docker/PostgreSQL/WSL no disponibles | Ninguna | Bloqueadas por infraestructura local ausente |

Completa una fila solo después de ejecutar la solicitud y comprobar el resultado. No incluyas tokens, passwords, OTP, claves ni valores de hash.

## Defectos y bloqueos históricos (línea base anterior a AUTH-R)

1. Las fallas actuales de `VerifyEmailUseCaseTest` y `SmtpNotificationAdapterTest` están documentadas arriba; se dejaron intactas para conservar la línea base y no ocultar defectos.
2. La cuenta nueva queda `PENDING_VERIFICATION`. Mail deshabilitado/no capturable impide completar el onboarding por API y por tanto bloquea login real sin canal o activación controlada del usuario de laboratorio.
3. No hay operador RBAC inicial; positivos administrativos requieren aprovisionamiento controlado de una cuenta descartable.
4. Recuperación no permite obtener el token porque el adapter está indisponible; la respuesta neutral no implica recuperación completa.
5. MFA necesita proveedor de correo y configuración local; no se ha probado el flujo real.
6. La integración actual se llama `PostgresV5IntegrationTest`, apunta solo hasta migración 5 y es opt-in. Migración V6 y seguridad/concurrencia de sesión no están demostradas por esa prueba.
7. Las pruebas automatizadas compilan y ejecutan, pero la suite falla por los cuatro resultados de test indicados; no se afirma éxito global.
8. Hay deriva en documentos existentes: `AUTHENTICATION_AND_AUTHORIZATION.md` afirma que solo registro/login son públicos, mientras `SecurityConfig` permite también refresh, recovery/reset, email verification y MFA; `FUNCTIONALITIES.md`/`DATABASE.md` solo listan V1–V5 aunque V6 existe, y el estado de account lockout está desactualizado. Este laboratorio sigue el código y deja pendiente alinear esas páginas temáticas.

## AUTH-R — 2026-12-18

Línea base reproducida: 96 pruebas, 89 satisfactorias, 2 fallos, 2 errores, 3 omitidas. Se corrigieron las causas de verificación de correo y SMTP, se explicitó la inserción R2DBC para identificadores de sesión y digest asignados y se añadió cobertura HTTP/R2DBC de persistencia y concurrencia sobre un PostgreSQL 17 aislado en WSL. Flyway aplicó V1–V6 sobre una base vacía. El resultado final de Maven Wrapper `clean test` fue BUILD SUCCESS (exit 0): 106 pruebas satisfactorias, 0 fallos, 0 errores, 0 omitidas. Los ocho casos PostgreSQL se ejecutaron realmente. Se utilizó JavaMailSender mock para todos los envíos de la integración. La entrega de correo real, el canal real de recuperación y la integración con Gateway/frontend permanecen pendientes. El registro de comandos, códigos de salida y resultados actuales se encuentra en [docs/TESTING.md](../../docs/TESTING.md).
