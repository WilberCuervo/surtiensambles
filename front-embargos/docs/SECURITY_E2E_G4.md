# G4 — Integración local de la plataforma base de seguridad

## Arquitectura del laboratorio

Chrome ejecuta Angular 19 en `http://localhost:4200` y se comunica por HTTP con Gateway en `http://localhost:8080`. El proyecto Compose `surtiensambles-security-g4` contiene Gateway (Java 25), `ms-auth` (Java 21), PostgreSQL 17 y Mailpit. Gateway resuelve `ms-auth` por DNS de Compose y `ms-auth` resuelve PostgreSQL y SMTP local por los alias `postgres` y `mailpit`.

Los puertos publicados son 8080 (Gateway), 18025 (interfaz Mailpit) y 55432 (PostgreSQL para la suite de integración JDBC/R2DBC de Windows), vinculados exclusivamente a loopback de WSL. El puerto 8081 de autenticación y el SMTP interno 1025 no están publicados. El volumen `surtiensambles-security-g4_postgres-data` y la red del proyecto son exclusivos del laboratorio. Los datos operativos existentes utilizan otro proyecto y otro puerto.

Playwright se incorpora como dependencia de desarrollo porque Jasmine/Karma prueban componentes y servicios con dependencias controladas. La suite G4 utiliza Chrome instalado, sin descargar otro navegador. Inicia Angular en modo desarrollo para utilizar las herramientas de depuración Angular que permiten invocar el HttpClient y el Router existentes cuando no hay pantallas administrativas. No modifica la aplicación en producción para exponer credenciales ni agrega pantallas de prueba. Captura de pantalla, vídeo y trazas están desactivados para evitar almacenar datos de autenticación.

## Preparación y arranque en Windows 11

Desde PowerShell, seleccionar JDK 21 y empaquetar `ms-auth` usando `mvnw.cmd package`; seleccionar JDK 25 y empaquetar `ms-gateway-em` usando `mvn.cmd clean package`. Mantener ambos JAR disponibles en sus directorios `target`. Instalar las dependencias de frontend con `npm ci` desde `front-embargos`.

Si WSL suspende Docker entre ejecuciones, mantener una terminal independiente con `wsl.exe -d Ubuntu -- sleep 3600` durante el laboratorio y finalizar esa orden con Ctrl+C al terminar.

Desde `front-embargos`:

```powershell
node e2e/lab.mjs start
```

El script genera una clave privada RSA, su clave pública, contraseña PostgreSQL, pepper OTP y contraseña sintética mediante un generador criptográfico en `e2e/.env`, ignorado por Git. Utiliza el mismo archivo en ejecuciones posteriores para preservar las credenciales y el volumen de prueba. El archivo no debe copiarse a otro ambiente. Comprueba Compose en modo silencioso, espera health del Gateway y una respuesta HTTP real de `ms-auth`. Registra cuatro usuarios a través de API, solicita y confirma correo mediante Mailpit y provisiona el operador inicial con los seis permisos administrativos reales mediante SQL **exclusivamente en la base `g4_security`**. Los identificadores son `g4admin`, `g4limited`, `g4mfa` y `g4restricted`; este último queda deshabilitado.

El servicio de autenticación dispone de un indicador global de MFA `MFA_ENABLED`. Para probar el modo MFA se recrea solamente el contenedor de aplicación del laboratorio con el indicador activo, conservando PostgreSQL. Se vuelve a desactivar al terminar las pruebas. Se usan 25 segundos para access token y 12 segundos para desafío OTP en Compose G4, sin modificar los TTL de configuración productiva.

### Operación manual

- Iniciar Angular con `npm start -- --host 127.0.0.1 --port 4200` y abrir `http://localhost:4200`.
- Comprobar `http://localhost:8080/actuator/health` y el estado de los contenedores del proyecto aislado.
- Utilizar uno de los usuarios sintéticos y la contraseña generada en el archivo local `e2e/.env`.
- Para MFA, ejecutar `node e2e/lab.mjs mfa-on`, iniciar sesión con `g4mfa` y consultar el correo capturado en `http://localhost:18025`. `node e2e/lab.mjs mfa-off` restaura el modo de prueba habitual.
- Finalizar Angular con Ctrl+C. `node e2e/lab.mjs stop` detiene exclusivamente los cuatro servicios de este proyecto, conservando el volumen aislado.

### Pruebas automatizadas

Cerrar cualquier servidor Angular manual antes de Playwright para garantizar que prueba la compilación local correcta. Con el laboratorio activo:

```powershell
node e2e/lab.mjs regression-auth
& .\node_modules\.bin\playwright.cmd test --config=playwright.config.ts
```

La regresión de autenticación crea una base adicional con prefijo `auth_r_it_g4_` dentro del PostgreSQL G4 para ejecutar todas las pruebas opt-in sin interferir con las cuentas del navegador. La suite E2E controla la caída y recuperación de servicios del laboratorio y entrega respuestas HTTP determinadas en casos de fallo de transporte; la rotación real se verifica con solicitudes reales a Gateway y `ms-auth`. Los resultados específicos se documentan tras la ejecución.

Las suites Angular existentes se ejecutan mediante `ng run angular-login:test-auth`, `ng run angular-login:test-rbac` y `ng run angular-login:test-shell`, con `--watch=false --browsers=ChromeHeadless --progress=false`. Para el build usar `npm run build -- --progress=false`. La regresión del Gateway se ejecuta con JDK 25 y `mvn clean package`.

## Política de sesión y defecto corregido

El access token, refresh token y perfil permanecen en memoria. Recargar el navegador elimina la memoria y solicita autenticación aunque la sesión del servidor todavía esté vigente. La autorización HTTP definitiva depende de `ms-auth`; Angular interpreta `permissions` del JWT vigente y Gateway verifica la firma RS256, emisor, audiencia y expiración.

La primera ejecución real de navegador mostró que al alcanzar el TTL de acceso, el layout privado navegaba a login antes de iniciar la rotación. El test `access expiry renews a live browser session` agotó 36 segundos esperando una respuesta de refresh y la captura accesible mostró el formulario de login. Se corrigió exclusivamente `PrivateLayoutComponent` para utilizar `resolveNavigationSession` al detectar un estado `expired` con sesión renovable. El mismo coordinador de refresh compartido por guards e interceptor evita una segunda solicitud. El contenido protegido se oculta durante la renovación y las políticas activas se reevaluan al terminar. Se agregó una regresión Angular en `authorization.spec.ts` y se repitió la prueba real.

La concurrencia del servidor produce una sola rotación válida cuando dos peticiones distintas presentan la misma credencial opaca, revocando la familia al detectar reutilización. El cliente evita esa situación coordinando las solicitudes concurrentes y respuestas 401 tardías. Ante una respuesta de refresh indeterminada, elimina las credenciales y redirige a login, aun si PostgreSQL ya confirmó la rotación.

Los JWT emitidos antes de logout, revocación explícita y detección de reutilización continúan siendo aceptados hasta `exp`. La comprobación experimental a través de Gateway devuelve 200 para el JWT anterior y 401 para el refresh revocado. Al retirar un permiso, el JWT anterior con ese permiso conserva su acceso y el nuevo JWT obtenido por refresh devuelve 403 en el endpoint administrativo. El TTL efectivo en G4 es 25 segundos, verificado con `exp - iat`; después de expiración se obtiene 401. La ventana residual máxima es el TTL de acceso, configurable entre 1 y 900 segundos en `ms-auth`. El proyecto no dispone de revocación inmediata distribuida de JWT. La política de expiración real de refresh y sesión absoluta se verifica adicionalmente por las pruebas PostgreSQL opt-in.

## Regresión (2026-12-18)

| Comprobación | Código de salida | Resultado |
| --- | ---: | --- |
| Angular `test-auth` | 0 | 25/25 satisfactorias |
| Angular `test-rbac` | 0 | 23/23 satisfactorias, incluida nueva regresión de layout |
| Angular `test-shell` | 0 | 7/7 satisfactorias |
| Angular `npm run build -- --progress=false` | 0 | Build exitoso; advertencia 882,90 kB inicial frente a presupuesto de 500 kB |
| Angular `npm test -- --watch=false --browsers=ChromeHeadless --progress=false` | 1 | Bloqueada en compilación por los siete errores TypeScript históricos: dos importaciones y cinco referencias a `apiPrefix` |
| `ms-auth` con `MSAUTH_PG_IT=true` | 0 | 106/106 satisfactorias; 8 casos PostgreSQL reales, incluidos V5, concurrencia SQL y HTTP/R2DBC |
| Gateway `mvn clean package` (Java 25) | 0 | 19/19 satisfactorias, JAR construido |
| Compose `config --quiet` y `up --build --wait` | 0 | Imagen construida, PostgreSQL y Gateway healthy y login inválido HTTP 400 a través de `ms-auth` |
| Playwright con Chrome real | 0 | 9/9 casos satisfactorios en 5 minutos; 0 fallos, 0 omitidos |

Las suites específicas Angular suman 55 pruebas. En Java se registraron cero fallos, errores y omisiones. Se conserva la suite general Angular sin eliminar ni deshabilitar pruebas heredadas.

## Pruebas E2E ejecutadas

| Caso | Evidencia |
| --- | --- |
| Portal, login incorrecto/correcto, perfil, returnUrl, dashboard, recarga, logout y nueva autenticación | Chrome, Angular, Gateway y `ms-auth` reales; storage y cookies inspeccionados |
| Cuenta restringida | Login denegado para la cuenta `DISABLED` sintética |
| RBAC y actualización tras refresh | Usuario limitado recibe 403 sin salida del dashboard; administrador consulta roles y permisos; asignación y retiro de rol vía API y renovación actual de Angular cambian el resultado HTTP |
| Concurrencia real y revocación | Dos refresh simultáneos devuelven 200 y 401, la familia queda revocada; JWT residual tras revocación explícita y reutilización, rechazo tras expiración |
| Vencimiento de access token | Renovación automática real, misma sesión, nuevo par de tokens, dashboard conservado |
| Concurrencia y 401 tardíos del cliente | Dos solicitudes HttpClient con el access anterior se envían al Gateway real después de su vencimiento; se retrasa la entrega de la segunda respuesta 401. Solo se observa un refresh y las peticiones terminan en 200 |
| Refresh rechazado e indeterminado | Revocación real y 401; un refresh se ejecuta en el servidor real y Playwright pierde la respuesta mediante error de conexión controlado. Una petición, reautenticación y reutilización del anterior rechazada |
| Resiliencia y recuperación | Caídas y arranques reales de `ms-auth` y Gateway. Respuestas controladas 500/503 a HttpClient verifican que conserva la sesión válida |
| MFA | Correo SMTP real entregado a Mailpit, guard bloquea navegación privada, código inválido, reenvío, código correcto, dashboard y desafío expirado |

El uso de Playwright para demoras, desconexiones y respuestas 500/503 controladas se limita a estos casos de resiliencia. Las respuestas 401 tardías, el consumo del refresh y los flujos de autenticación, autorización y MFA provienen de los servicios reales. La navegación y menús asociados a permisos se validan con la suite Angular RBAC (23 casos), dado que todavía no existen módulos administrativos reales.

## Dictamen

G4 completada y validada como plataforma base de seguridad funcional para el desarrollo local del MVP de Surtiensambles. Todas las pruebas de aceptación de la plataforma base y su regresión específica pasaron con servicios reales. El commit de cierre G3 es `6b37ef2` y la rama de integración resulta `feature/security-e2e-integration`. La plataforma puede servir de base para comenzar el ERP comercial tras la decisión del usuario sobre el siguiente módulo; el desarrollo de dicho módulo queda fuera de G4.

La preparación para producción permanece pendiente de los puntos siguientes, incluida la compatibilidad externa y los controles operativos de seguridad.

## Pendientes para producción

- SMTP con proveedor operativo real y adaptador de recuperación de contraseña.
- Evaluación y rotación autorizada de credenciales históricas potencialmente expuestas.
- Confirmación de consumidores externos de las rutas heredadas retiradas, documentadas en G3.
- Siete errores TypeScript históricos y advertencia de tamaño de bundle.
- Decisión de arquitectura y alcance de revocación inmediata de access tokens, según necesidades de riesgo del ERP.
- Validaciones de carga, rate limiting, gestión de claves, operación, recuperación y despliegue seguro en infraestructura productiva.

Offline-first Nivel 2 y desarrollo de microservicios comerciales se mantienen como alcance futuro.
