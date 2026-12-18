# Fase 2A — Política de sesión del frontend

**Estado:** análisis comparativo; ninguna alternativa queda seleccionada definitivamente.  
**Base comprobada:** `ms-auth` devuelve `refreshToken` en el cuerpo de `AuthResponse`; no se encontró emisión de cookies en su código actual. La integración en ejecución permanece pendiente.

## 1. Requisitos y hechos verificados

- Angular debe comunicarse únicamente con Gateway.
- Access token RS256: TTL efectivo configurable por backend, acotado por código a 1–900 segundos.
- Refresh token: rotatorio, asociado a sesión/familia; reutilización detectada revoca la familia.
- Logout requiere Bearer y refresh token; logout global revoca las sesiones del sujeto.
- Login puede responder `mfaRequired` y `challengeId`; ese resultado no representa una sesión.
- No se deben guardar contraseñas, OTP, JWT ni refresh tokens en logs, URL, telemetría ni IndexedDB.

La autorización real será siempre del Gateway y del backend. Guard e interfaz de permisos sólo mejoran la experiencia de navegación.

## 2. Alternativa A — Tokens sólo en memoria

### Diseño conceptual

Un `SessionStore` en memoria mantiene access token, refresh token, expiraciones, `sessionId`, identidad y permisos durante la vida de la pestaña. `AuthApiAdapter` usa Gateway; interceptor y guard dependen de la fachada de sesión, no del almacenamiento del navegador.

| Aspecto | Evaluación |
| --- | --- |
| XSS | Reduce el riesgo de extracción persistente: al no existir Web Storage ni IndexedDB, un ataque no puede recuperar token después de recargar. No elimina el riesgo mientras el código malicioso se ejecuta con la sesión activa. |
| Refresh | Viable: una única operación de refresh coordina solicitudes 401 concurrentes y reintenta cada solicitud original una vez. |
| Recarga/cierre | La sesión se pierde porque ambos tokens se descartan; se requiere login de nuevo. |
| Experiencia | Menor continuidad, pero comportamiento claro para equipos compartidos y MVP. |
| Offline | Una operación local puede registrarse sin red si está autorizada por la política offline, pero no se puede renovar una sesión expirada. No se confirma negocio offline sólo por conservar una pantalla abierta. |
| Cambio de usuario | Limpieza natural por cierre/recarga; logout debe limpiar la memoria y los datos locales del usuario. |
| Implementación | No requiere cambio de contrato backend. |

Si se pierde conectividad y vence el access token, el frontend debe marcar la sesión como no validable en línea. Puede permitir lectura offline previamente autorizada y operaciones que la matriz offline clasifique como intención local, pero debe bloquear sincronización, administración y cualquier confirmación que exija autorización actual. Al recuperar red, debe exigir reautenticación antes de sincronizar si no conserva un refresh token válido en memoria.

## 3. Alternativa B — Cookie HttpOnly para refresh

### Viabilidad con el estado actual

No es una capacidad existente: el controlador devuelve el refresh token en JSON y no usa `ResponseCookie` ni `Set-Cookie`. Por tanto, no puede resolverse configurando Angular. Requeriría cambio coordinado y probado de contrato en `ms-auth`, y posiblemente reglas explícitas del Gateway.

### Diseño necesario si se aprueba

- `ms-auth` emitiría refresh token como cookie `HttpOnly`, `Secure` en producción, con `Path` limitado al endpoint de refresh/logout y `SameSite` escogido según topología.
- El navegador enviaría la cookie a Gateway con `withCredentials` sólo si frontend y Gateway son distintos orígenes. CORS del Gateway debería tener origen explícito y `allowCredentials=true`; nunca `*`.
- El body de refresh/logout dejaría de exponer el refresh token a JavaScript o se migraría bajo un contrato versionado.
- Al usar cookies que el navegador adjunta automáticamente, se requeriría análisis y protección CSRF: misma procedencia reduce superficie; si hay origen cruzado, usar tokens anti-CSRF y validación de `Origin`/`Referer` según el diseño del backend.
- Logout debe expirar la cookie además de revocar la sesión de servidor.

| Aspecto | Evaluación |
| --- | --- |
| XSS | Mejor protección del refresh token frente a lectura JavaScript; access token en memoria sigue expuesto durante sesión activa. |
| CSRF | Aumenta superficie porque las cookies viajan automáticamente; requiere defensas de backend/Gateway. |
| Recarga/cierre | Puede sostener sesión tras recarga mientras la cookie y la sesión servidor sean válidas. |
| Desarrollo | Requiere CORS/credentials coherentes o proxy/mismo origen; `Secure` requiere HTTPS salvo reglas especiales de localhost. |
| Offline | No ayuda a renovar sin red; sólo mejora la reanudación cuando vuelva conectividad. |
| Implementación | Exige cambios, migración de contrato y pruebas de seguridad. |

## 4. Matriz comparativa

| Criterio | A: memoria | B: cookie HttpOnly | Observación |
| --- | --- | --- | --- |
| Persistencia tras recarga | No | Sí, si cookie/sesión viven | Decisión de producto y seguridad. |
| Access token | Memoria | Memoria recomendada | No persistir access token en Web Storage. |
| Refresh token | Memoria | Cookie no accesible a JS | El contrato actual sólo soporta A. |
| XSS | Menor persistencia, riesgo activo | Mejor para refresh, riesgo activo persiste | Ninguna opción sustituye CSP, sanitización y control de dependencias. |
| CSRF | Bajo, token Bearer explícito | Requiere protección deliberada | La cookie cambia el modelo de amenaza. |
| Refresh coordinado | Necesario | Necesario | Evita reutilizar un refresh rotatorio. |
| Equipos compartidos | Favorable | Requiere cookie de sesión y logout muy estrictos | Debe limpiarse también caché/IndexedDB de usuario. |
| Cambios en ms-auth | No | Sí | El backend actual no emite cookie. |
| Cambios en Gateway | Sólo integración actual | Posibles CORS/CSRF/headers | Definir por propietario Gateway. |
| Angular | Directo | `withCredentials`, sin leer refresh | Angular no crea seguridad de cookie por sí solo. |
| Offline-first | Lectura/intención local condicionada | Igual; no renueva offline | Cookies no resuelven conectividad. |
| Mantenimiento | Menor | Mayor, multipropiedad | Requiere pruebas de navegador y despliegue. |

## 5. Reglas comunes, independientemente de la elección

1. El resultado MFA sólo almacena `challengeId` temporalmente en memoria; no guarda OTP.
2. Un estado `refreshInFlight` compartido asegura una sola rotación; las solicitudes restantes esperan o se cancelan de manera explícita.
3. Ante refresh inválido, reutilizado, expirado o fallo definitivo: limpiar estado de sesión, cancelar solicitudes reintentables y dirigir a login. Nunca reintentar indefinidamente.
4. Logout explícito intenta revocación en línea; aun si la red falla, limpia estado local y marca operaciones pendientes como no sincronizables hasta reautenticar.
5. Los datos offline se particionan por `userId` y contexto organizacional futuro; no se reutilizan entre usuarios.
6. El cambio de usuario o logout borra/inhabilita la caché privada y cola de ese usuario conforme a política de retención aprobada.

## 6. Recomendación técnica no vinculante

Para un primer MVP, **tokens exclusivamente en memoria** es la alternativa de menor superficie adicional y compatible con el contrato actual. Acepta la reautenticación al recargar y no debe prometer continuidad offline más allá de la vida de sesión.

Para una experiencia persistente futura, cookie HttpOnly es preferible a Web Storage para refresh tokens, pero sólo después de diseñar y probar contrato backend, CSRF, CORS, dominio, `Path`, `SameSite`, `Secure` y logout. Esta recomendación no selecciona estrategia definitiva.

## 7. Decisiones que corresponden al usuario

1. Aceptar o no reautenticación tras recargar en el MVP.
2. Si se exige continuidad, autorizar un cambio coordinado de contrato cookie HttpOnly y definir propietario de CSRF/CORS.
3. Definir tiempo de bloqueo offline y qué lecturas/intenciones son permitidas después de vencer credenciales.
4. Aprobar política de limpieza de datos offline para logout, cambio de usuario y equipos compartidos.
5. Autorizar una prueba integrada con Gateway, `ms-auth` y cuentas locales no productivas.

## 8. Cierre Fase 2A.3 — Política aprobada para el MVP

Las decisiones siguientes sustituyen las opciones abiertas de este documento para el alcance MVP actual:

1. Access token y refresh token vivirán **sólo en memoria** de la aplicación activa.
2. No se usarán `localStorage`, `sessionStorage`, IndexedDB, Cache API ni otro almacenamiento del navegador para tokens.
3. Al recargar o cerrar el navegador se descarta la sesión y se exige autenticación nueva.
4. El refresh podrá ejecutarse únicamente mientras la aplicación sigue activa, conserva el refresh token en memoria y tiene conectividad. Debe respetar la rotación existente de `ms-auth` y coordinar una sola solicitud concurrente.
5. Si se pierde conectividad y expira el access token, se bloquean sincronizaciones y acciones que exigen autorización de servidor. Las lecturas offline autorizadas conservan su marca de antigüedad; no se convierten en autorización real.
6. No se modificará `ms-auth` para emitir cookies HttpOnly en este MVP. Cookie HttpOnly queda como evolución futura, no como decisión pendiente para iniciar Fase 2B.

### 8.1 Cierre de sesión, cambio de usuario y dispositivos compartidos

Cerrar sesión limpia por completo el estado de sesión en memoria, pero **no elimina automáticamente** las operaciones pendientes. Éstas se conservan segregadas por su propietario y no pueden ser leídas, modificadas ni sincronizadas por otro usuario. El cambio de usuario deja inaccesible la partición anterior; nunca debe reutilizar tokens, datos de sesión ni permisos de la cuenta previa.

El XSS sigue siendo riesgo mientras una sesión viva: memoria reduce la persistencia, no evita que código malicioso activo actúe como el usuario. Continúan siendo obligatorios controles de dependencias, sanitización, CSP cuando la plataforma la defina y ausencia de logs con secretos.

### 8.2 Compatibilidad con el contrato actual

La política es compatible con `ms-auth` porque `AuthResponse` entrega access y refresh token en el cuerpo y `refresh` rota el token. La incompatibilidad está en el frontend heredado: espera cookie de refresh y persiste el access token en `localStorage`. Su sustitución pertenece a Fase 3; no se implementa en este cierre.

## 9. Evolución futura no aprobada para el MVP

Cookie HttpOnly puede reabrirse después de diseñar un contrato de respuesta, `Path`, `SameSite`, `Secure`, CORS/credenciales, CSRF y logout con los propietarios de `ms-auth` y Gateway. No debe interpretarse como requisito para la Fase 2B ni como una alternativa que Angular pueda habilitar por sí solo.
