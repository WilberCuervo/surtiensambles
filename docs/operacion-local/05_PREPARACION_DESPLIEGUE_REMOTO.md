# 05 — Preparación preliminar de despliegue remoto

Este documento prepara una decisión técnica independiente del proveedor. Todavía no se ha elegido servidor, dominio, proveedor SMTP o infraestructura definitiva. Es una guía de diseño y requisitos, no evidencia de un despliegue remoto ejecutado. La línea base G4 certifica el MVP local.

## 1. Dimensionamiento inicial

Estimación de partida para un entorno pequeño de integración o demostración, a revisar con medidas reales bajo carga antes de una puesta en producción:

| Recurso | Estimación inicial | Consideraciones |
| --- | --- | --- |
| CPU | 4 vCPU | Dos JVM, BCrypt, firma/verificación RSA, PostgreSQL, Nginx y proxy |
| RAM | 8 GB | JVM Gateway y auth, PostgreSQL, caché de SO, proxy y margen operativo |
| Disco | 80 GB SSD | Imágenes, logs limitados, WAL, base de datos y espacio operativo; respaldos aparte |
| Entorno de producción pequeño | 4–8 vCPU, 8–16 GB RAM, almacenamiento medido | Depende de usuarios simultáneos, latencia, tamaño DB, carga y disponibilidad objetivo |

Estas cifras son estimaciones, no mediciones del repositorio. Medir CPU/RAM mediante `docker stats`, disco, conexiones DB, duración de login/refresh, latencia p95/p99, tasa de fallos, concurrencia, coste BCrypt, colas SMTP y crecimiento de WAL. Definir SLO, RPO/RTO y volumen esperado con el propietario del ERP. Un único servidor es un punto único de fallo; aislamiento real, recuperación probada y estrategia de disponibilidad se deciden según riesgo.

## 2. Sistema operativo, plataforma y redes

Preferir una distribución Linux LTS con soporte de seguridad, por ejemplo Ubuntu Server LTS, con Docker Engine y plugin Compose instalados mediante documentación oficial de esa versión. Usar arquitectura compatible con imágenes Java 21/25, PostgreSQL 17 y Nginx; construir imágenes inmutables etiquetadas con el commit verificado, sin `.env` ni secretos en contextos. Registrar versión/digest, dependencias y análisis de vulnerabilidades.

```mermaid
flowchart LR
    A[Navegador externo] -->|HTTPS 443| B[Proxy inverso]
    B -->|SPA| C[Angular Nginx]
    B -->|／api／| D[Gateway]
    D -->|Red privada| E[ms-auth]
    E -->|Red datos| F[PostgreSQL 17]
    E -->|SMTP seguro| G[Proveedor aprobado]
    F --> H[Respaldo cifrado privado]
```

Separar red pública (solo reverse proxy), red de aplicación (Gateway y `ms-auth`) y red de datos (auth y DB). Compartir redes solo donde exista dependencia necesaria. Publicar a Internet únicamente HTTPS 443 y opcional 80 para redirección/validación de certificado, SSH restringido a una red/VPN o IP autorizada. No publicar 8080/8081/5432 o Mailpit. Para administración DB use acceso privado o túnel autorizado. Reglas firewall de host y reglas del proveedor deben considerar publicaciones Docker, comprobar desde fuera del servidor que solo los puertos aprobados están accesibles. Mailpit permanece únicamente en desarrollo y pruebas.

## 3. DNS, dominio, HTTPS y reverse proxy

Después de elegir dominio y servidor, configurar registros DNS A/AAAA del nombre aprobado hacia la dirección pública y HTTPS mediante certificado confiable renovado automáticamente. Mantener redirección HTTP → HTTPS, TLS moderno, límites de tamaño, rate limits de login/OTP, timeouts compatibles, headers seguros y protección ante abuso. Validar renovación de certificado, cadena completa y expiración.

Preferir un mismo origen HTTPS para SPA y API (`https://<dominio-aprobado>` y rutas `/api/...` mediante proxy a Gateway). El Nginx actualmente versionado sirve únicamente SPA con fallback; no implementa reverse proxy a Gateway. Angular compila `gatewayBaseUrl=http://localhost:8080`, válido solo para desarrollo local. Antes de remoto debe aprobarse y aplicar una configuración de build/runtime para el origen final, así como el proxy de `/api` o configuración CORS de origen HTTPS exacto. No desplegar el build local esperando que localhost apunte al servidor. En diseño de mismo origen, el proxy conserva paths, métodos, Bearer y JSON; la autorización continúa en `ms-auth`, firma/claims en Gateway. Si se elige API de subdominio diferente, configurar CORS explícito para el origen de Angular. No aceptar comodines, ni credenciales CORS sin una necesidad nueva aprobada.

## 4. Configuración y secretos

Definir issuer y audiencia finales, claves RSA exclusivas del entorno, TTL según el análisis de riesgo (implementación permite 1–900 s), sesiones absolutas, SMTP real y MFA acorde al alcance. Proteger claves privadas (solo `ms-auth`), pepper OTP y credenciales DB/SMTP con mecanismos de secreto externos al código, rotación controlada y política de custodia. Los contenedores Gateway reciben solo clave pública. La versión actual lee variables de entorno; una estrategia de secret manager, archivos montados o inyección equivalente debe mantener el contrato y proteger accesos a Docker/host. Utilizar cuentas de operación separadas, mínimos privilegios DB, registro de cambios y acceso MFA donde proceda. No reutilizar `.env` ni claves locales, no trasladar los usuarios dummy o correos capturados. El bootstrap productivo del primer administrador exige identidad verificada, aprobación DBA/seguridad y auditoría; el SQL de este manual está explícitamente limitado al laboratorio.

## 5. Datos, respaldos y recuperación

Persistir PostgreSQL en almacenamiento fiable, con cifrado en reposo y controles de acceso. Acordar capacidad y alertas de disco, WAL, conexiones y latencia. Aplicar Flyway en una ventana controlada después de comprobar el respaldo. Preparar migraciones compatibles con rollback de aplicación o forward fixes. Establecer backups periódicos cifrados, copia fuera del servidor, retención según requisitos del proyecto, control de acceso y comprobación de checksums. Definir RPO/RTO; si se necesita recuperación a un instante, evaluar estrategia de archivado WAL y restauración. Probar restauración de forma periódica en un ambiente aislado; documentar tiempos y resultados. Gestionar las claves de firma según política de custodia y recuperación, separadas de dumps de DB.

## 6. Monitorización, logs y actualizaciones

Exponer health de Gateway y el de `ms-auth` a una red privada de monitorización, con acceso restringido; validar disponibilidad de cada dependencia (PostgreSQL, SMTP) y alertar sobre reinicios, caídas, latencia, errores 5xx, saturación de CPU/RAM/disco y certificado. Añadir métricas y alertas de seguridad de login bloqueado, reutilización de refresh, anomalías de MFA y errores de migración, sin incluir datos sensibles. Rotar logs Docker, limitar tamaño, correlacionar errores por `correlationId`, y fijar política de retención, acceso y auditoría. La métrica health Gateway por sí sola no demuestra servicio aguas abajo; incorporar sondas autorizadas de funcionalidad.

Usar desarrollo, pruebas y producción separados (DB, red, credenciales, claves, dominios e imágenes); pipeline de build y suites que incluya regresión de seguridad y E2E en entorno de pruebas. Versionar imágenes por commit/tag y digest, verificar dependencias e imágenes, asegurar disponibilidad de la referencia previa, plan de actualización/rollback, comprobación de migraciones y prueba smoke posterior. No automatizar actualizaciones productivas sin validación de compatibilidad de Flyway. Documentar runbook de incidentes y responsables de infraestructura y seguridad.

## 7. Requisitos pendientes antes de producción

| Pendiente | Condición de cierre |
| --- | --- |
| Proveedor SMTP real | Entrega segura a direcciones verificadas, autenticación TLS, pruebas y límites de abuso |
| Recuperación de contraseña | Adaptador operativo y E2E positivo/negativo sin divulgar reset tokens |
| Credenciales históricas | Inventario, revisión de exposición y rotación autorizada; sin reproducir valores históricos |
| Rutas heredadas retiradas | Confirmar consumidores externos y plan de migración; ver [G3](../../ms-gateway-em/docs/G3_ENTORNOS_Y_DESPLIEGUE.md) |
| JWT residual | Decidir si la ventana hasta exp es aceptable o requiere revocación inmediata. No introducir listas/introspección sin arquitectura aprobada |
| Errores Angular heredados | Resolver o retirar módulos históricos conforme a alcance aprobado, conservar suites |
| Bundle | Medir y optimizar presupuesto inicial (G4 882,90 kB frente a 500 kB) |
| Pruebas de carga | Definir capacidad, escenarios de concurrencia, latencia y rate limiting |
| Operación y seguridad | TLS/DNS/proxy, secrets, hardening, firewall, monitoreo, backups/restore, auditoría y actualizaciones |

La selección de infraestructura, proveedor, dominio, el cambio de configuración de Angular/Gateway para TLS y los despliegues remotos requieren decisiones posteriores. La plataforma local certificada permite avanzar con pruebas manuales y, cuando el propietario autorice el siguiente módulo, con el desarrollo comercial del MVP. No se ha iniciado `ms-producto`.
