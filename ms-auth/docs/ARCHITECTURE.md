# Arquitectura de `ms-auth`

## Estado y alcance

Este documento describe el código y configuración inspeccionados en el repositorio (22-oct-2026). No declara que todos los flujos estén listos para producción. La guía local `AGENTS.md` define a `ms-auth` como propietario de identidad y seguridad de Surtiensambles. No se deben importar a este servicio modelos, reglas o procesos de dominios ajenos sin requisitos explícitos de Surtiensambles.

Stack declarado por `pom.xml`: Java 21, Spring Boot 3.5.14, WebFlux, Reactor, Spring Security, R2DBC/PostgreSQL, Flyway, Maven y JJWT 0.12.6. La persistencia de ejecución usa R2DBC; Flyway usa JDBC para las migraciones.

## Vista hexagonal

```mermaid
flowchart LR
  Client[Cliente HTTP] --> Entry[Controladores WebFlux / DTO]
  Entry --> In[Puertos de entrada / casos de uso]
  In --> App[Servicios y casos de uso]
  App --> Domain[Dominio: modelos, value objects, excepciones]
  App --> Out[Puertos de salida]
  Out --> DB[Adaptadores PostgreSQL R2DBC]
  Out --> Crypto[Adaptadores BCrypt, JWT y crypto]
  Out --> Notify[Adaptador SMTP / notificación no disponible]
  Entry --> Sec[Spring Security reactivo / filtro JWT]
  Sec --> Out
```

## Responsabilidades y dependencias

- `domain`: modelos, value objects, catálogo de errores y excepciones. No debe depender de WebFlux, R2DBC, Spring Security ni clases HTTP.
- `application`: puertos `in` y `out`, servicios y casos de uso; coordina reglas y dependencias a través de interfaces.
- `infrastructure.entrypoints.reactiveweb`: controladores, DTO, mappers web y respuesta de errores.
- `infrastructure.drivenadapters`: persistencia, mapeo de filas, SMTP, BCrypt, criptografía y auditoría.
- `infrastructure.helpers.security` y `configuration`: ensamblaje Spring, seguridad WebFlux y propiedades.

La dirección esperada es entrada → aplicación → dominio y aplicación → puertos; infraestructura implementa esos puertos. No todo está uniformado aún: se observan casos de uso en `application.usecase` y servicios que implementan puertos en `application.service`; además, algunos endpoints dependen directamente de clases de aplicación concretas.

## Flujo de petición

```mermaid
sequenceDiagram
  participant C as Cliente
  participant S as SecurityWebFilterChain
  participant W as Controller WebFlux
  participant U as Puerto/caso de uso
  participant A as Adaptador R2DBC/JWT
  participant P as PostgreSQL
  C->>S: HTTP + Bearer (salvo rutas públicas)
  S->>A: Verificar JWT RS256
  A-->>S: identidad y permisos
  S->>W: Principal autenticado
  W->>U: comando/identificador validado
  U->>A: puerto de salida reactivo
  A->>P: Mono/Flux
  P-->>A: resultado
  A-->>U: modelo de dominio
  U-->>W: resultado
  W-->>C: DTO y estado HTTP
```

## Patrones observados

Puertos y adaptadores, inversión de dependencias parcial, mappers entre DTO/entidad/dominio, inyección por constructor, programación reactiva, configuración por propiedades, handler global de errores, token refresh rotatorio y migraciones versionadas. `DomainArchitectureTest` verifica aislamiento arquitectónico del dominio. No se debe inferir que exista una implementación uniforme de Clean Architecture en todos los paquetes.

## Decisiones y límites

- JWT RS256 exige claves RSA de al menos 2048 bits, pareja coincidente, `issuer`, `audience`, algoritmo literal `RS256` y TTL de acceso 1–900 s.
- JWT se firma y verifica localmente; la autorización del filtro consume el claim de permisos. Revisar límites de revocación de access tokens antes de usar en producción.
- Passwords usan BCrypt. Refresh tokens y códigos se almacenan como hashes; revisar cada caso de uso y la configuración antes de afirmar cobertura completa.
- R2DBC es reactivo, pero Flyway/JDBC es una operación de arranque aparte. No introducir JDBC/JPA bloqueante en el camino WebFlux.
- Docker Compose define PostgreSQL 17 y servicio en 8081; las claves y variables obligatorias deben proporcionarse en el entorno.
- No se verificó ejecución de build ni despliegue en esta tarea documental.

## Evidencia

`pom.xml`; paquetes bajo `src/main/java/com/empresarial/auth`; `SecurityConfig`, `JwtService`, `UseCaseConfig`, adaptadores PostgreSQL y `DomainArchitectureTest`.
