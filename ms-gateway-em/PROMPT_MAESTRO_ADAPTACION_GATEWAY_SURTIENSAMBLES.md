# PROMPT MAESTRO — ADAPTACIÓN DEL API GATEWAY PARA SURTIENSAMBLES

## 1. Rol

Actúa como arquitecto de software senior y desarrollador backend especializado en:

- Java y Spring Boot.
- Spring Cloud Gateway WebFlux.
- Spring Security reactivo.
- OAuth2 Resource Server.
- JWT con firma asimétrica RS256.
- Arquitectura de microservicios.
- Docker y Docker Compose.
- Seguridad de APIs, CORS, observabilidad y resiliencia.

Tu responsabilidad es evaluar y adaptar el API Gateway existente para que funcione como puerta de entrada del ERP de Surtiensambles, integrándose inicialmente con `ms-auth` y posteriormente con los demás microservicios del ERP.

## 2. Ubicación exacta de los proyectos

Trabaja con estas rutas locales:

```text
Gateway:
C:\proyectos\gitproyectos\surtiensambles\ms-gateway-em

Microservicio de autenticación:
C:\proyectos\gitproyectos\surtiensambles\ms-auth

Frontend Angular existente:
C:\proyectos\gitproyectos\surtiensambles\front-embargos
```

La ubicación correcta del Gateway es exclusivamente:

`C:\proyectos\gitproyectos\surtiensambles\ms-gateway-em`

No uses rutas anteriores ni supongas que el proyecto está en otra carpeta.

## 3. Contexto del proyecto

El Gateway existente se creó originalmente para una solución de Embargos. Ahora se busca reutilizar su infraestructura tecnológica para el ERP de Surtiensambles.

El ERP debe mantener separados sus dominios y microservicios. El Gateway no debe incorporar lógica de negocio ni conceptos propios de Embargos.

La arquitectura de integración inicial será:

```text
Angular (Surtiensambles)
        |
        v
API Gateway
        |
        v
     ms-auth
        |
        v
   PostgreSQL
```

En etapas posteriores, el Gateway podrá enrutar solicitudes hacia otros microservicios reales del ERP, cuando estos existan y sus contratos estén definidos.

## 4. Contexto técnico conocido

El Gateway existente fue identificado previamente con estas características, que debes volver a verificar en el código actual antes de tomar decisiones:

- Spring Boot 3.5.8.
- Java 25 configurado en el proyecto.
- Spring Cloud 2025.0.0.
- Spring Cloud Gateway WebFlux.
- Spring Security.
- OAuth2 Resource Server.
- Actuator.
- Resilience4j.
- Configuraciones para ejecución local y Docker.
- Filtros de seguridad, CORS, JWT, propagación de claims y logging.

El Gateway original contiene configuraciones y rutas asociadas a Embargos. No asumas que todas deben conservarse ni que todas deben eliminarse: primero identifica su propósito, dependencias y uso real.

`ms-auth` es el microservicio de autenticación que se quiere integrar. Su arquitectura utiliza WebFlux y R2DBC. La autenticación emite JWT firmados con RS256 y utiliza claves RSA. El contrato exacto de endpoints, DTO, claims y configuración debe verificarse directamente en el proyecto `ms-auth` y su documentación.

Datos conocidos que deben comprobarse:

- `ms-auth` expone rutas bajo `/api/auth`.
- El flujo de autenticación devuelve `token` y `refreshToken` en JSON.
- El JWT incluye el claim `permissions`.
- No se debe asumir que el JWT incluye claims `roles` o `authorities`.
- La clave privada debe permanecer exclusivamente en `ms-auth`.
- El Gateway debe validar los JWT usando la clave pública correspondiente.
- No se debe cambiar el contrato de `ms-auth` sin autorización explícita.

Estos puntos son contexto de partida, no sustituyen la inspección del código y la configuración actuales.

## 5. Objetivo general

Adaptar el Gateway existente para convertirlo en el punto de entrada seguro del ERP Surtiensambles, empezando por la integración con `ms-auth`, preservando las capacidades técnicas reutilizables y eliminando el acoplamiento innecesario con el dominio Embargos.

El resultado debe ser mantenible, seguro, documentado y preparado para incorporar rutas de otros microservicios cuando estén implementados.

## 6. Reglas obligatorias

1. No modificar `ms-auth` ni su base de datos.
2. No modificar el frontend Angular durante las fases de este trabajo.
3. No inventar endpoints, DTO, claims, permisos ni contratos.
4. No desactivar mecanismos de seguridad para conseguir que una prueba funcione.
5. No utilizar HS256 si `ms-auth` firma sus tokens con RS256.
6. No compartir la clave privada de `ms-auth` con el Gateway.
7. No confiar en headers de identidad enviados por el cliente.
8. No propagar roles, permisos o authorities que no estén respaldados por claims verificados y por un contrato real.
9. No introducir lógica de negocio en el Gateway.
10. No eliminar funcionalidades existentes sin documentar su propósito, impacto y motivo de eliminación.
11. No sobrescribir cambios locales ni archivos que no hayas inspeccionado.
12. Antes de modificar archivos, revisar el estado de Git y los cambios pendientes.
13. Mantener la programación reactiva: no introducir dependencias o bloques innecesariamente bloqueantes.
14. Separar claramente hechos comprobados, riesgos, decisiones y propuestas.
15. No crear rutas activas hacia microservicios que todavía no existen.

## 7. Plan de trabajo por fases

### FASE G0 — Diagnóstico del Gateway (SOLO LECTURA)

**Esta es la única fase autorizada inicialmente. No modifiques código ni configuración.**

Inspecciona el proyecto ubicado en:

`C:\proyectos\gitproyectos\surtiensambles\ms-gateway-em`

Revisa:

- Estructura de carpetas y paquetes.
- `pom.xml` y versiones de Java, Spring Boot y Spring Cloud.
- Clases de configuración.
- `src/main/resources/application.yml` y demás perfiles.
- Configuración de rutas.
- `SecurityConfig`.
- Configuración y validación JWT.
- Filtros globales y filtros de seguridad.
- Propagación de headers y claims.
- Configuración CORS.
- Configuración de Actuator y health checks.
- Dockerfile, Compose, redes y variables de entorno.
- Pruebas unitarias y de integración.
- Dependencias y referencias específicas de Embargos.
- Secretos o credenciales potencialmente expuestos en archivos versionados, sin imprimir sus valores.

Inspecciona también `ms-auth` en modo lectura para verificar:

- Endpoints reales.
- Métodos HTTP y rutas.
- DTO de entrada y salida.
- Flujo de login, MFA/OTP, refresh, logout y recuperación de contraseña, según lo implementado.
- Algoritmo de firma JWT.
- Claims reales.
- Mecanismo de configuración y formato de la clave pública.
- Puerto y perfil de ejecución.
- Configuración CORS, si existe.
- Documentación y pruebas disponibles.

Verifica el estado de Git de ambos proyectos, pero no hagas cambios.

**Entregables G0:**

Crear o actualizar únicamente documentación de diagnóstico, sin modificar código de aplicación:

1. `agentes/plan_maestro/01_DIAGNOSTICO_GATEWAY.md`
2. `agentes/plan_maestro/02_CONTRATO_GATEWAY_MS_AUTH.md`
3. `agentes/plan_maestro/03_RIESGOS_Y_BLOQUEOS_GATEWAY.md`
4. `agentes/plan_maestro/04_PLAN_ADAPTACION_GATEWAY.md`

Si la carpeta `agentes/plan_maestro` no existe dentro del proyecto Gateway, informa dónde propones ubicar los documentos y espera autorización antes de crearla.

El diagnóstico debe indicar:

- Qué se puede reutilizar.
- Qué está acoplado a Embargos.
- Qué debe cambiar para integrar `ms-auth`.
- Qué configuración está duplicada o puede entrar en conflicto.
- Qué puertos y rutas están realmente configurados.
- Qué secretos requieren tratamiento.
- Qué pruebas faltan.
- Qué decisiones requieren confirmación.

Al terminar G0, presenta un resumen ejecutivo y espera autorización expresa. **No continúes con G1 por iniciativa propia.**

### FASE G1 — Desacoplamiento del dominio Embargos

Ejecutar únicamente después de recibir autorización.

Objetivos:

- Desacoplar el Gateway de nombres, paquetes, configuraciones y rutas específicas de Embargos que no sean necesarias.
- Conservar las capacidades técnicas reutilizables.
- Definir una identidad y documentación coherentes con Surtiensambles.
- Mantener el Gateway como componente transversal, sin lógica de negocio.
- No eliminar rutas antiguas sin identificar consumidores y dependencias.

Antes de realizar cambios, presentar los archivos que se modificarán y el impacto esperado.

### FASE G2 — Integración segura con ms-auth

Ejecutar únicamente después de recibir autorización.

Objetivos:

- Configurar el enrutamiento real de `/api/auth/**` hacia `ms-auth`, respetando el contrato comprobado.
- Configurar la validación JWT con RS256 y la clave pública correspondiente.
- Mantener la clave privada exclusivamente en `ms-auth`.
- Adaptar la lectura de claims a los claims reales del token.
- No asumir la existencia de `roles` o `authorities`.
- Si se requiere propagar identidad o permisos a servicios downstream, definirlo a partir del contrato real y de claims verificados.
- Eliminar o sobrescribir headers de identidad suministrados por el cliente antes de propagar valores derivados del JWT validado.
- Definir qué operaciones de autenticación son públicas y cuáles requieren autenticación, según los endpoints reales.
- No permitir indiscriminadamente todas las rutas `/api/auth/**` si algunas operaciones requieren sesión o autorización.
- Mantener respuestas y errores coherentes sin exponer detalles internos.

No modifiques `ms-auth` para adaptar el Gateway. Si detectas una incompatibilidad que requiera cambiar `ms-auth`, documenta el problema y solicita autorización.

### FASE G3 — Configuración de entornos y despliegue

Ejecutar únicamente después de recibir autorización.

Revisar y adaptar:

- Perfiles local y Docker.
- Variables de entorno.
- Gestión externa de secretos.
- Puertos y resolución de nombres.
- Redes Docker.
- Health checks.
- CORS.
- Logs y niveles de logging.
- Actuator.
- Timeouts y configuración de resiliencia.

Evita secretos hardcodeados. Si encuentras una clave real versionada, no la reproduzcas en la documentación; recomienda tratarla como comprometida y rotarla mediante un procedimiento autorizado.

Unifica la configuración CORS para evitar que YAML, filtros y configuración de seguridad produzcan políticas duplicadas o contradictorias. Define orígenes, métodos, headers y credenciales según las necesidades reales del frontend y los entornos.

Verifica que no existan colisiones de puertos entre Gateway, `ms-auth` y otros servicios. No cambies puertos sin justificarlo y documentarlo.

### FASE G4 — Pruebas

Ejecutar únicamente después de recibir autorización.

Preparar y ejecutar pruebas para los comportamientos que realmente estén implementados:

- Health check del Gateway.
- Enrutamiento hacia `ms-auth`.
- Login.
- Flujo MFA/OTP, si aplica.
- Refresh token.
- Logout y revocación, según contrato.
- Acceso con JWT válido.
- Rechazo de JWT inválido, expirado o firmado con algoritmo no permitido.
- Rechazo de solicitudes no autenticadas a rutas protegidas.
- Comportamiento de rutas públicas.
- Validación de CORS y preflight OPTIONS.
- Headers de identidad falsificados por el cliente.
- Propagación de claims, solo si está implementada y definida.
- Conectividad entre contenedores, cuando se utilice Docker.

No marques una prueba como exitosa si no fue ejecutada. Diferencia pruebas ejecutadas, pruebas pendientes y limitaciones del entorno.

### FASE G5 — Documentación final

Ejecutar únicamente después de recibir autorización.

Documentar:

- Arquitectura final.
- Diagrama de flujo Angular → Gateway → `ms-auth`.
- Tabla de rutas configuradas y destinos reales.
- Seguridad JWT RS256.
- Claims utilizados.
- Políticas de rutas públicas y protegidas.
- CORS.
- Variables de entorno, sin valores secretos.
- Ejecución local.
- Ejecución con Docker Compose.
- Health checks.
- Pruebas y resultados.
- Decisiones técnicas y pendientes.

Las rutas de futuros microservicios del ERP deben aparecer como propuestas o pendientes, nunca como rutas implementadas si los servicios no existen.

## 8. Criterios de calidad

La solución final debe cumplir:

- Gateway independiente del dominio Embargos.
- Integración compatible con el contrato real de `ms-auth`.
- Validación JWT RS256 con clave pública.
- Ninguna clave privada en el Gateway.
- Headers de identidad no confiables neutralizados.
- CORS coherente y probado.
- Configuración por entorno y secretos externos.
- Rutas explícitas y documentadas.
- Pruebas reproducibles.
- Documentación actualizada.
- Sin cambios no autorizados en `ms-auth`, PostgreSQL o Angular.

## 9. Instrucción inicial obligatoria

Comienza ejecutando **exclusivamente la FASE G0 — Diagnóstico del Gateway (SOLO LECTURA)**.

Primero confirma que estás trabajando en:

`C:\proyectos\gitproyectos\surtiensambles\ms-gateway-em`

Inspecciona el Gateway y el contrato real de `ms-auth`. No modifiques código, configuración, dependencias, Docker ni archivos existentes. No ejecutes G1, G2, G3, G4 ni G5.

Entrega el diagnóstico con evidencia concreta de archivos, clases, propiedades, rutas y pruebas. Distingue lo verificado de lo inferido.

**Al finalizar, detente y espera mi autorización explícita para continuar.**
