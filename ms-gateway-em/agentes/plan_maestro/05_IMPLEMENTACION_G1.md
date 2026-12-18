# Implementación G1 — Desacoplamiento de identidad

**Estado:** COMPLETADA  
**Fecha:** 2026-11-27  
**Alcance:** identidad y estructura del Gateway. No se implementó integración con `ms-auth`.

## Cambios aplicados

| Archivo o grupo | Cambio | Motivo |
|---|---|---|
| `pom.xml` | Grupo `com.surtiensambles`, artefacto/nombre `ms-gateway` y descripción de Surtiensambles. | Separar la identidad de publicación y metadatos de Embargos. |
| `../../src/main/resources/application.yml`, `application.properties`, `application-docker.yml` | `spring.application.name` pasó a `ms-gateway`. | Alinear la identidad reportada en todos los perfiles sin modificar rutas, puertos ni seguridad. |
| `src/main/java/com/surtiensambles/gateway/**` | Paquetes físicos y declarados para aplicación, configuración y filtros. | Eliminar la referencia Java a `com.jtccia.embargos.gateway`. |
| `MsGatewayApplication` | Sustituye `MsGatewayEmApplication` como clase principal. | Eliminar nombre heredado de la aplicación. |
| `src/test/java/com/surtiensambles/gateway/MsGatewayApplicationTests.java` | Paquete, ruta física y nombre de prueba actualizados. | Mantener coherencia con la nueva clase principal. |

No se modificaron los cuerpos funcionales de `SecurityConfig`, `JwtDecoderConfig`, `CorsConfig`, `CorsAwareAuthenticationEntryPoint`, `ClaimsForwardingFilter` ni `LoggingFilter`; sólo cambió su paquete. No se modificaron `Dockerfile`, `compose.yaml`, la red, los puertos, los destinos de rutas, el algoritmo JWT ni `ms-auth`.

El banner se revisó y no contenía terminología de Embargos; se mantuvo para evitar un cambio visual no necesario en esta fase.

## Matriz de rutas heredadas

| Id / paths | Estado G1 | Motivo y tratamiento |
|---|---|---|
| `reader`: `/api/process-document-auto/**`, `/api/pawsl/**`, `/api/clasificacion/**`, `/api/train/**`, `/api/process-document-manual/**` | PENDIENTE DE CONFIRMACIÓN | EMBARGOS-SPECIFIC. No eliminar sin identificar consumidores. Su destino local 8081 entra en conflicto potencial con `ms-auth`; se resolverá por configuración posterior. |
| `extractor`: `/api/oficio-extractor/**` | PENDIENTE DE CONFIRMACIÓN | EMBARGOS-SPECIFIC; servicio y consumidor no verificados. |
| `process`: `/api/process/**` | PENDIENTE DE CONFIRMACIÓN | EMBARGOS-SPECIFIC; conservar temporalmente. |
| `managers`: `/api/catalogos/**`, `/api/parametros/**`, `/api/catalogosTipoCuenta/**`, `/api/catalogosTipoProceso/**` | PENDIENTE DE CONFIRMACIÓN | Su pertenencia al dominio Surtiensambles no está demostrada. No se migra ni elimina. |
| `orquestador`: `/api/flowdocuments/**`, `/api/traindocumentsflow/**` | PENDIENTE DE CONFIRMACIÓN | EMBARGOS-SPECIFIC; conservar hasta identificar consumidores. |
| `seguridad`: `/v1/**` | MIGRAR O REEMPLAZAR | Destino `ms-security-em` y contrato heredado. G2 integrará `ms-auth` con rutas reales, sin retirar esta ruta antes de un plan de compatibilidad. |
| `validation`: `/api/verificacion/**` | PENDIENTE DE CONFIRMACIÓN | EMBARGOS-SPECIFIC; no hay consumidor confirmado. |
| `notifications`: `/api/notifications/**` | PENDIENTE DE CONFIRMACIÓN | El destino Docker no está configurado; conservar para evitar una ruptura no evaluada. |
| `/api/auth/**` hacia `ms-auth` | PROPUESTA, NO IMPLEMENTADA | G2 solamente; no se creó ruta ficticia ni se cambió seguridad. |

## Dependencias heredadas que permanecen

- Paquetes de rutas, URIs y nombres de servicios legacy en `../../src/main/resources/application.yml` y perfil Docker.
- Servicio/contenedor `ms-gateway-em` en `compose.yaml`, conservado porque una modificación puede afectar automatizaciones o consumidores externos no identificados.
- Modelo JWT HMAC, reglas de autorización, CORS y forwarding heredados, intencionalmente intactos hasta G2/G3.
- Dependencias Spring Cloud Gateway, Resource Server, Actuator y Resilience4j; esta última sigue sin uso configurado.

## Validación

| Verificación | Resultado |
|---|---|
| Referencias textuales Embargos/JTCCIA en código Java | No se encontraron tras el cambio de paquetes. |
| Rutas físicas y paquetes Java | Alineados bajo `src/main/java/com/surtiensambles/gateway` y `src/test/java/com/surtiensambles/gateway`. |
| Build y prueba de contexto | Ejecutado con `mvn -q test`: BLOQUEADO antes de compilar porque el JDK disponible no admite `release 25`. Maven informó `release version 25 not supported`; no se ejecutó la prueba de contexto. |
| Pruebas de rutas, JWT, CORS, Docker | Fuera de G1; planificadas para G2–G4. |

## Riesgos pendientes para G2 y G3

1. Sustituir HMAC por RS256 requiere clave pública, issuer y audience de `ms-auth` por un canal seguro.
2. La política CORS está duplicada y los headers de identidad son falsificables en rutas públicas; G2/G3 deben resolverlo sin relajar seguridad.
3. Cambiar nombres de servicio/container o retirar rutas exige confirmar consumidores primero.
4. La conectividad Docker con `ms-auth`, health checks y niveles de logging requieren diseño y pruebas de G3/G4.
5. El entorno de desarrollo o CI debe disponer de JDK 25 para validar el proyecto sin modificar la versión Java configurada en G1.
