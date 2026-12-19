# 03 — Pruebas manuales con Postman y Angular

## 1. Importación de archivos

En la aplicación Postman de escritorio, abra un espacio local de trabajo de pruebas. Use **Import** para cargar estos dos archivos JSON de colección 2.1 y entorno:

- [Surtiensambles — colección local](postman/surtiensambles-local.postman_collection.json).
- [Surtiensambles — entorno local sin secretos](postman/surtiensambles-local.postman_environment.json).

Seleccione el entorno `Surtiensambles — Local manual (sin secretos)`. Mantenga los valores que introduzca solo en su ámbito local; evite sincronizarlos, compartirlos o exportar el entorno con los valores actuales. Contraseñas, OTP, desafíos y tokens de los archivos se entregan vacíos, tipificados como sensibles. En cada solicitud encontrará propósito, controlador/caso de uso, método, body, acceso, resultado esperado y comprobación. La [referencia de API](02_ADMINISTRACION_USUARIOS_ROLES_PERMISOS.md#5-contratos-http) contiene los modelos completos, permisos y fallos frecuentes.

La colección contiene 54 solicitudes en 14 carpetas. **Ejecute solicitudes individualmente mediante Send. No lance el Collection Runner para toda la colección**, porque varios pasos dependen de un correo local, una identidad concreta o una acción de administración explícita. Los scripts `pm.test` comprueban códigos HTTP y respuestas esperadas; los de captura guardan id/credenciales del resultado. Los pasos sensibles se protegen con el valor de confirmación de un solo uso `confirmAction=AUTORIZO_LOCAL_DESCARTABLE`. Ante ausencia de confirmación o token requerido el script previo omite el envío mediante `pm.execution.skipRequest()` (en versiones que lo soportan). Esto no sustituye revisar el destino ni el sujeto de cada petición. [Referencia oficial de Postman](https://learning.postman.com/docs/tests-and-scripts/write-scripts/postman-sandbox-reference/pm-execution/).

Las peticiones públicas tienen `noauth`; las protegidas usan Bearer `{{accessToken}}` o `{{testAccessToken}}`. Modifique los valores locales de variables; para cuerpos editables utilice las variables, ya que el script previo serializa el JSON correctamente incluso con caracteres especiales. El entorno bloquea URLs fuera de `http://localhost:8080` o `http://127.0.0.1:8080`. La aplicación Postman puede mostrar las credenciales recibidas en su panel de respuesta; no copie las respuestas de autenticación a tickets, logs o informes.

### Variables operativas

| Variables | Propósito |
| --- | --- |
| `gatewayBaseUrl` | `http://localhost:8080`, puerto del laboratorio |
| `username`, `email`, `password` | Cuenta que se registra/inicia sesión; contraseña ingresada localmente |
| `userId` | Usuario objetivo para RBAC, capturado en registro o suministrado manualmente |
| `profileUserId` | Identidad del JWT principal, capturada al consultar perfil |
| `accessToken`, `refreshToken`, `sessionId` | Sesión principal; se sustituyen juntos al iniciar login/refresh válido |
| `roleId`, `roleCode`, `roleName`, `roleDescription` | Rol objetivo, default LOCAL_CONSULTA |
| `permissionId`, `permissionCode`, `permissionName`, `permissionDescription` | Permiso objetivo, default ROLE_READ |
| `verificationToken`, `challengeId`, `otpCode` | Valores de confirmación y MFA, obtenidos de Mailpit o respuesta API |
| `testUsername`, `testPassword`, `testAccessToken`, `testRefreshToken`, `testSessionId`, `testUserId`, `testChallengeId`, `testOtpCode` | Sesión de una **cuenta sintética distinta** de la principal, usada para negativos y mutaciones de sesión/perfil |
| `previousTestRefreshToken` | Token anterior capturado solo por rotación descartable; limpiar al terminar |
| `updateUsername`, `updateEmail`, `newPassword`, `resetToken`, `wrongPassword`, `invalidToken`, `invalidOtpCode` | Parámetros de cambio y escenarios negativos. `resetToken` solo mediante canal legítimo futuro. |
| `confirmAction` | Confirmación de una operación sensible. Colocar `AUTORIZO_LOCAL_DESCARTABLE` antes de un envío individual y comprobar que quedó limpia después. |

## 2. Orden recomendado

| Carpeta | Operación y resultado |
| --- | --- |
| 00 — Verificación de infraestructura | Health Gateway 200 UP, preflight 200 permitido, login vacío 400 (destino real) |
| 01 — Bootstrap administrativo | Solo descripción del procedimiento DBA del manual 02; no existe endpoint. Ejecutar después del paso 02 y verificación del primer usuario. |
| 02 — Registro | 201 PENDING_VERIFICATION, 202 solicitud correo, 200 verified=true confirmación |
| 03 — Login | 200 con tokens o desafío. Login principal y login descartable están separados. |
| 04 — Perfil | 200 propio/alias; actualización, cambio de contraseña y eliminación lógica exclusivamente en cuenta sintética y con confirmación. |
| 05 — Roles | 201 crear rol; 200 consultar y, bajo confirmación, modificar/desactivar rol controlado. |
| 06 — Permisos | 201 crear permiso ausente o 409 duplicado del bootstrap; 200 consultas. Cambios/desactivación afectan globalmente al permiso: solo en una base adicional aislada, nunca en el catálogo inicial operativo. |
| 07 — Asignaciones RBAC | 204 al vincular/revocar rol o permiso; revisar `userId`, `roleId` y `permissionId` antes de mutar. |
| 08 — Permisos efectivos | 200 consulta RBAC administrativa; 403 de cuenta sin `ROLE_READ`, seguido de perfil 200. |
| 09 — MFA | Con MFA local activo, login devuelve desafío, 401 código incorrecto, 202 reenvío y 200 código correcto. |
| 10 — Refresh | 200 sustitución del par y mantenimiento de sessionId. Refresh descartable guarda el anterior solo para el negativo deliberado. |
| 11 — Sesiones | 200 propias; 204 revocar una o todas de cuenta descartable. |
| 12 — Logout | 204 cerrar sesión seleccionada; valores sensibles limpiados. |
| 13 — Negativas | 401 sin JWT/inválido, credencial errónea, refresh descartable revocado/reutilizado; recuperación neutral y reset inválido. |

Para comenzar, ejecute 00, luego 02, siga bootstrap en [manual 02](02_ADMINISTRACION_USUARIOS_ROLES_PERMISOS.md#2-crear-la-cuenta-wcuervo-y-el-primer-administrador), inicie nuevamente sesión principal, consulte perfil y catálogos. Cree los roles de operador y consulta y sus asignaciones. Deje eliminación lógica, desactivación de permisos, cambios de contraseña y reutilización para cuentas o bases de prueba descartables. Si usa el mismo entorno para registrar otra cuenta, restore `username/password` principal antes de volver a autenticar; `userId` permanece como objetivo separado de `profileUserId`. La cuenta `wcuervo` no debe usarse como `testUsername`.

### MFA

En el [entorno manual](01_DESPLIEGUE_LOCAL_MANUAL.md#6-arranque-con-compose), active `MFA_ENABLED=true`, recree `ms-auth` y espere health/routing. Login de `demo.mfa` devuelve desafío y ningún token. Use Mailpit local para leer `Your sign-in verification code`. Copie los seis dígitos al valor `otpCode` (principal) o `testOtpCode` (descartable). Envíe la solicitud correspondiente. Para probar reenvío, use `challengeId` vigente, solicite el 202 y confirme que llegó un mensaje nuevo. El OTP anterior deja de ser válido. Pruebe código incorrecto diferente en una sesión de prueba y vencimiento esperando más de 300 segundos (o TTL configurado). 202 de reenvío por sí solo no confirma envío. Tras finalizar, desactive MFA si quiere recuperar login directo y recree el contenedor local.

### Refresh, revocación y pruebas negativas

Use **Refresh principal** solo con el `refreshToken` de la sesión que quiere mantener. En 200 valide que los dos tokens cambiaron como corresponda, que `sessionId` es el mismo y que la fecha de access se actualizó. No active el reenvío, reintento automático ni un loop del Runner. Si el resultado es incierto, aunque se haya cortado la conexión, elimine manualmente `accessToken`, `refreshToken`, `sessionId` y vuelva a login. El servidor puede haber consumido el token. Un reintento en tal situación se considera reutilización.

Para el negativo de reuse, **Login descartable** con `demo.sinpermisos`, **Refresh descartable** una vez, y únicamente entonces **Reutilizar refresh anterior DESCARTABLE** con confirmación. Debe devolver 401; después **Refresh descartable ya revocado** también devuelve 401 para la credencial de reemplazo. No replique el escenario contra la cuenta principal. En escenario diferente, obtenga una nueva sesión descartable, consulte sesiones propias, revoque por `testSessionId` y compruebe rechazo del siguiente refresh. Los access tokens emitidos antes pueden funcionar hasta `exp`, como demostró G4. Descarte valores locales al terminar.

## 3. Ejemplos cURL equivalentes

La [referencia cURL](postman/REFERENCIA_CURL.md) contiene las mismas solicitudes organizadas por carpeta para PowerShell `curl.exe` y Bash WSL. Utiliza JSON serializado desde variables y entrada estándar, evitando que caracteres como `#`, comillas o `$` se alteren por el shell. Ejecute solo la línea elegida y analice su código de estado, sin imprimir un cuerpo que contenga material de sesión.

## 4. Pruebas manuales en Angular

1. Inicie infraestructura y el frontend en la modalidad elegida. Abra `http://localhost:4200`, seleccione **Iniciar sesión**. Pruebe acceder directamente a `/app/dashboard` sin sesión: conduce a login con retorno interno. Verifique un intento de login incorrecto controlado.
2. Con MFA apagado, inicie sesión con `wcuervo` y su contraseña dummy local. El dashboard debe mostrar el username autenticado en el encabezado. En DevTools > Network puede comprobar `GET /api/users/me` HTTP 200; evite copiar sus headers o respuestas. El MVP muestra el shell y el menú de módulos futuros, aún sin pantallas administrativas.
3. Salga e inicie con `demo.sinpermisos`. Puede acceder al dashboard y perfil propios. Compare `GET /api/roles` (403) mediante Postman con el JWT de esa identidad, y `GET /api/users/me` (200). La visibilidad de menús y guards con rutas de permiso está cubierta por la suite RBAC Angular G4; no hay rutas administrativas reales que mostrar con permisos en este MVP.
4. Active MFA en el laboratorio y entre con `demo.mfa`: aparece la pantalla de verificación. El acceso privado requiere código vigente. Lea el OTP en Mailpit, pruebe un código incorrecto, solicite reenvío y complete con el código más reciente. Compruebe dashboard. Si espera más allá de la expiración, deberá autenticar nuevamente o reenviar cuando el desafío aún sea elegible.
5. Con sesión activa, espere el TTL efectivo de access token del laboratorio (300 s). En Network observe una única llamada de refresh con 200 y permanencia del dashboard; el par de credenciales rota. Si falla, Angular pide autenticación según política. No intente forzar un nuevo refresh desde Postman con el token del navegador.
6. Recargue la página completa. El guard conduce a login. El access token y refresh token se guardan exclusivamente en memoria de Angular; no deben aparecer en localStorage, sessionStorage, IndexedDB ni cookies de sesión. La recarga exige nueva autenticación. Inicie de nuevo y compruebe el retorno al dashboard.
7. Pulse **Salir**. Verifique HTTP 204 de logout si la sesión y backend estaban disponibles, formulario de login y navegación directa a `/app/dashboard` denegada sin sesión. Un JWT firmado previamente puede permanecer válido hasta su expiración; la aplicación descarta sus credenciales en el cliente.

La evidencia automatizada de estas interacciones con Chrome, incluido el flujo SMTP local y la renovación concurrente, se encuentra en [G4](../../front-embargos/docs/SECURITY_E2E_G4.md). Para ejecutar nuevamente la certificación automatizada, use el entorno G4 documentado después de detener el manual. Los TTL y cuentas G4 son diferentes.
