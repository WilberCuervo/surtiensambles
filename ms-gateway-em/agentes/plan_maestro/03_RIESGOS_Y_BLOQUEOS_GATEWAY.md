# Riesgos y bloqueos del Gateway

**Fase:** G0  
**Estado:** PENDIENTE DE AUTORIZACIÓN PARA G1.

| Prioridad | Hecho / riesgo | Evidencia | Mitigación posterior |
|---|---|---|---|
| CRÍTICA | Decoder HMAC incompatible con JWT RS256. | `JwtDecoderConfig` usa `SecretKey`; `ms-auth` firma RS256. | G2: decoder RSA con clave pública, issuer/audience y algoritmo permitido. |
| CRÍTICA | Se detectó secreto simétrico fijo. | Configuración local; valor no reproducido. | Tratar como comprometido, rotar y externalizar. |
| CRÍTICA | Sin ruta Gateway → `ms-auth`. | No hay `/api/auth/**` ni URI de `ms-auth`. | G2: ruta explícita y configurable. |
| CRÍTICA | `/api/**` exige JWT. | `SecurityConfig`. | G2: allowlist exacta; no permitir indiscriminadamente `/api/auth/**`. |
| ALTA | Claims incompatibles. | Filtro usa `authorities`/`roles`; `ms-auth` usa `permissions`. | G2: consumir sólo claim validado o no propagar aún. |
| ALTA | Headers de identidad falsificables en rutas públicas. | Filtro sólo los elimina con principal JWT; CORS permite dichos headers. | G2: eliminarlos antes de todo forwarding. |
| ALTA | CORS duplicado y divergente. | Dos YAML, Java y entry point CORS. | G3: una política por entorno y pruebas preflight/401. |
| ALTA | Rutas y destinos Embargos activos. | `../../src/main/resources/application.yml` y perfil Docker. | G1: inventario de consumidores antes de retirar. |
| MEDIA | Colisión potencial 8081. | `reader` local y `ms-auth` usan 8081. | G1/G3: separar destinos por configuración. |
| MEDIA | Docker sin ruta/red verificada para `ms-auth`. | Gateway usa `em-net`, no hay URI auth. | G3: red y DNS de servicio explícitos. |
| MEDIA | TRACE/DEBUG de Gateway. | YAML local y Docker. | G3: niveles seguros y sanitización. |
| MEDIA | Actuator público en regla amplia. | `/actuator/**` permitido. | G3: limitar exposición a health/info necesarios. |
| MEDIA | Cobertura de pruebas insuficiente. | Sólo contexto. | G4: seguridad, rutas, CORS, spoofing y Docker. |

## Bloqueos de entorno

1. Los puertos 8080, 8081 y 8091 estaban cerrados; no se validaron routing, CORS, health ni headers reales.
2. Se desconocen consumidores de las rutas legacy; eliminarlas sin inventario rompería contratos.
3. No se dispone por canal seguro de clave pública, issuer, audience y destino de integración de `ms-auth`.
4. La semántica efectiva de CORS de ambos perfiles no fue probada contra la versión declarada de Spring Cloud.

## Hipótesis por validar

- Las estructuras CORS local y Docker pueden no producir el mismo resultado.
- Los destinos legacy Docker pueden no pertenecer a la red externa configurada.
- Los niveles TRACE/DEBUG podrían revelar datos sensibles en librerías del Gateway.

## Restricciones obligatorias

- Nunca trasladar la clave privada RSA de `ms-auth` al Gateway.
- No sustituir RS256 por HMAC ni desactivar validación.
- No confiar ni reenviar identidad suministrada por cliente.
- No convertir `permissions` en roles sin contrato explícito.
- No exponer secretos, tokens, OTPs ni valores de `.env`.
