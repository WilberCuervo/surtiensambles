# Contexto de la última intervención: protección de autenticación

Fecha: 2026-10-23

## Objetivo

Se implementó protección contra fuerza bruta por cuenta dentro de `ms-auth`, extendiendo el login existente y MFA sin cambiar otros microservicios ni tocar `authdb` o volúmenes.

## Estado previo inspeccionado

- El login ya normalizaba a `InvalidCredentialsException` los errores de credenciales y verificaba BCrypt en `boundedElastic`.
- El estado de identidad (`ACTIVE`, `DISABLED`, `DELETED`, pendiente) y el estado de la credencial ya se validaban, aunque la comprobación del login necesitó reordenarse para bloquear antes de validar la contraseña.
- MFA ya persistía desafíos OTP con hash, caducidad, máximo de intentos y reenvíos; el consumo correcto era atómico. MFA no consultaba el estado de bloqueo por cuenta.
- Ya existían `AuditPort`/`Slf4jAuditAdapter` de metadatos y las migraciones V1 a V5. No había contador de login fallido o bloqueo temporal por cuenta.
- Había pruebas unitarias de login, MFA, estados de usuario y pruebas PostgreSQL opcionales (`MSAUTH_PG_IT=true`).

## Implementación

- Nueva migración `V6__account_authentication_protection.sql`, tabla por usuario con intentos consecutivos y `locked_until`, llave foránea y borrado en cascada.
- Nuevo puerto `AccountProtectionRepository`, adaptador R2DBC/PostgreSQL y servicio de aplicación `AccountProtectionService`.
- El `UPSERT` de PostgreSQL actualiza el contador en una operación atómica. El inicio de sesión consulta bloqueo antes de validar la contraseña; errores de contraseña incrementan el contador.
- La verificación MFA consulta el mismo bloqueo, registra fallos de OTP en el contador de la cuenta y revisa usuario y credencial de nuevo antes de emitir sesión. Reenvío MFA también exige cuenta activa/no bloqueada y credencial activa.
- El contador se borra tras autenticación completa exitosa (tras validar MFA cuando aplique). Deshabilitados/eliminados no reciben sesión ni se penalizan con bloqueos por contraseña.
- Los errores externos siguen usando el error genérico de credenciales. Intentos con identidad inexistente se registran solo como evento sin guardar la identidad enviada. No se registran contraseñas, OTP, tokens ni secretos.
- Configuración añadida: `AUTH_MAX_FAILED_ATTEMPTS` (5 por defecto) y `AUTH_LOCK_DURATION_SECONDS` (900 s por defecto). Valores no positivos se rechazan al crear el servicio.
- Se documentó que el límite distribuido por IP requiere gateway o almacén compartido; no se añadió rate limiter local presentado como distribuido.

## Archivos propios de esta implementación

- `src/main/java/com/empresarial/auth/application/port/out/AccountProtectionRepository.java`
- `src/main/java/com/empresarial/auth/application/service/AccountProtectionService.java`
- `src/main/java/com/empresarial/auth/infrastructure/drivenadapters/postgres/adapter/AccountProtectionRepositoryAdapter.java`
- `src/main/resources/db/migration/V6__account_authentication_protection.sql`
- `src/test/java/com/empresarial/auth/application/AccountProtectionServiceTest.java`
- Cambios puntuales en `LoginUseCase.java`, `MfaService.java`, `UseCaseConfig.java`, `application.yaml`, `LoginUseCaseTest.java` y `MfaServiceTest.java`.
- `docs/account-protection.md`

El repositorio ya tenía numerosos cambios locales antes de esta tarea. Preservarlos fue una restricción expresa; no se limpiaron ni reformatearon. `application.yaml` y varios archivos de `ms-auth` también estaban modificados previamente.

## Validación registrada

- `.\mvnw.cmd clean test` (Windows): compiló y ejecutó 93 pruebas; 2 pruebas omitidas por condición de integración PostgreSQL. La suite terminó con 2 fallos y 2 errores en pruebas fuera del alcance: tres problemas en `VerifyEmailUseCaseTest` (stubs/expectativas) y uno en `SmtpNotificationAdapterTest.disabledMailFailsClosedWithoutCallingProvider` (espera otra excepción). No se ejecutó la suite base antes de empezar, así que no se atribuyen como fallos preexistentes. La prueba de contexto `MsAuthApplicationTests` terminó correctamente.
- Validación focalizada: `.\mvnw.cmd "-Dtest=AccountProtectionServiceTest,LoginUseCaseTest,MfaServiceTest,MsAuthApplicationTests" test` — 26 pruebas, 0 fallos, 0 errores; incluye bloqueo antes de consumir MFA y propagación de fallos de persistencia.
- `PostgresV5IntegrationTest` se omitió porque `MSAUTH_PG_IT=true` no estaba configurado. No se afirma que se haya ejecutado una integración real ni validado V6 contra PostgreSQL. No se borró/recreó `authdb`.

## Pendientes / limitaciones

- Añadir una prueba de integración PostgreSQL opt-in para migración V6, expiración de bloqueo y concurrencia real entre conexiones; ejecutar con una base de prueba aislada y `MSAUTH_PG_IT=true`.
- Completar pruebas del ciclo expiración/recuperación y respuestas HTTP comparables para usuario inexistente, deshabilitado y bloqueado.
- Revisar/fijar los cuatro fallos previos de `VerifyEmailUseCaseTest` y `SmtpNotificationAdapterTest` en una tarea separada, ya que son fuera del alcance de protección de cuentas.
- Rate limiting por IP distribuido continúa siendo responsabilidad de infraestructura compartida (gateway/Redis).

## Próximo paso recomendado

Resolver los fallos preexistentes de suite en `VerifyEmailUseCaseTest` y `SmtpNotificationAdapterTest`, luego habilitar una PostgreSQL aislada para validar V6 y concurrencia de la consulta atómica. Antes de reutilizar estas instrucciones, inspeccionar `git status` porque las modificaciones locales del repositorio pertenecen al usuario.
