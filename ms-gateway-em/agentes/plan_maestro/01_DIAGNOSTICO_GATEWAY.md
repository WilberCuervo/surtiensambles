# Diagnóstico técnico del API Gateway

**Fase:** G0 — solo lectura  
**Fecha:** 2026-11-27  
**Estado:** COMPLETADA; adaptación no iniciada.

## Alcance y evidencia

Se inspeccionó estáticamente `C:\proyectos\gitproyectos\surtiensambles\ms-gateway-em` y el contrato actual de `ms-auth`. No se ejecutaron build, pruebas ni cambios de configuración. En la comprobación, los puertos 8080, 8081 y 8091 no tenían listener; no existe evidencia de comportamiento en ejecución.

El Gateway comparte el repositorio Git raíz de Surtiensambles, en `main`; no es un repositorio independiente. Al inicio, `ms-gateway-em/` figuraba como directorio no rastreado y había cambios locales preexistentes amplios, incluido `ms-auth`. No se alteró ninguno.

## Estado comprobado

| Área | Evidencia |
|---|---|
| Plataforma | `pom.xml`: Spring Boot 3.5.8, Java 25, Spring Cloud 2025.0.0, WebFlux, Gateway Server WebFlux, OAuth2 Resource Server, Actuator y Resilience4j. |
| Aplicación | `com.jtccia.embargos.gateway.MsGatewayEmApplication`; paquete, artefacto y nombre conservan Embargos. |
| Puertos | Local y Docker: 8080. Compose publica `8080:8080`. |
| Seguridad | `SecurityConfig` reactivo permite `OPTIONS`, Actuator, `/health`, `/info`, `/fallback/**` y `/v1/auth/**`; exige autenticación para `/api/**` y lo restante. |
| JWT | `JwtDecoderConfig` crea un decoder HMAC-SHA256 con secreto simétrico. No usa clave pública RSA. |
| Filtros | `LoggingFilter` registra método, ruta, duración y estado. `ClaimsForwardingFilter` sólo sanea/reconstruye identidad si existe principal JWT. |
| Pruebas | Sólo `MsGatewayEmApplicationTests.contextLoads`; no hay pruebas de routing, CORS, JWT, spoofing, Docker o resiliencia. |
| Resiliencia | Dependencia presente, sin filtros CircuitBreaker ni configuración observada. |

## Rutas heredadas

| Id | Paths | Destino local | Destino Docker | Clasificación |
|---|---|---|---|---|
| `reader` | Procesamiento, PAWSL, clasificación, train y lectura manual | `localhost:8081` | `ms-reader-em:8081` | EMBARGOS-SPECIFIC |
| `extractor` | `/api/oficio-extractor/**` | 8061 | `ms-extractor-em:8061` | EMBARGOS-SPECIFIC |
| `process` | `/api/process/**` | 8083 | `ms-process-em:8083` | EMBARGOS-SPECIFIC |
| `managers` | Catálogos y parámetros heredados | 8070 | `ms-managersystem-em:8070` | PENDIENTE DE VALIDAR |
| `orquestador` | Flujos y entrenamiento documental | 8093 | `ms-orchestrator-em:8093` | EMBARGOS-SPECIFIC |
| `seguridad` | `/v1/**` | 8091 | `ms-security-em:8091` | EMBARGOS-SPECIFIC |
| `validation` | `/api/verificacion/**` | 8084 | `ms-validation-em:8084` | EMBARGOS-SPECIFIC |
| `notifications` | `/api/notifications/**` | 8050 | No configurado | PENDIENTE DE VALIDAR |

No hay predicate para `/api/auth/**` ni URI hacia `ms-auth`. El destino local de `reader` usa el puerto 8081, el mismo de `ms-auth`; aun con paths distintos, es una colisión de destino que debe eliminarse de la configuración futura.

## Clasificación

| Tipo | Elementos | Tratamiento |
|---|---|---|
| REUTILIZABLE | WebFlux, Gateway, Resource Server, patrón GlobalFilter, logging sin cuerpo/headers, Actuator y mecanismo de red Compose. | Conservar capacidad técnica. |
| REUTILIZABLE CON CAMBIOS | Seguridad, CORS, filtros, Docker/Compose y configuración de rutas. | Adaptar a RS256 y contratos reales. |
| EMBARGOS-SPECIFIC | Paquetes, nombres, banner, rutas y destinos de la tabla. | Inventariar consumidores antes de cambiar o retirar. |
| OBSOLETO PARA MS-AUTH | HMAC, secreto compartido, `/v1/auth/**`, claims `authorities`/`roles`. | Sustituir en G2. |
| PENDIENTE | Destinos legacy, consumidores, semántica CORS por perfil y exposición efectiva de Actuator. | Validar en G4. |

## CORS, despliegue y secretos

Existen tres políticas CORS: YAML local, YAML Docker y `CorsConfig.java`; difieren en orígenes, headers y estructura. `CorsAwareAuthenticationEntryPoint` vuelve a añadir headers CORS en 401. La política debe unificarse en G3.

El perfil local registra Gateway en `TRACE` y Docker en `DEBUG`; deben revisarse antes de producción para evitar exposición indirecta de datos sensibles. Compose depende de `em-net`, no declara healthcheck y Dockerfile presupone un JAR ya creado en `target/`.

No se leyó `.env`; está ignorado por Git. Se detectó material de clave simétrica fijo en configuración local, sin reproducirlo. Debe rotarse y externalizarse; no debe migrarse a Surtiensambles.
