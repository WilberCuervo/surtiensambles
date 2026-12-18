# Estructura del proyecto

## Árbol representativo (fuente: árbol presente)

```text
ms-auth/
├── AGENTS.md
├── pom.xml
├── Dockerfile
├── docker-compose.yml
├── docs/                         # guías existentes y documentación técnica
├── src/main/java/com/empresarial/
│   ├── MsAuthApplication.java
│   └── auth/
│       ├── domain/{model,valueobject,exception,catalog,constants}/
│       ├── application/
│       │   ├── model/
│       │   ├── port/{in,out}/
│       │   ├── service/
│       │   └── usecase/{auth,identity,password,session}/
│       └── infrastructure/
│           ├── configuration/
│           ├── drivenadapters/{postgres,notification,password}/
│           ├── entrypoints/reactiveweb/{controller,dto,exception,mapper}/
│           └── helpers/security/
├── src/main/resources/
│   ├── application.yaml
│   ├── application-docker.yaml
│   └── db/migration/V1...V5__*.sql
└── src/test/java/com/empresarial/
    ├── auth/{domain,application,infrastructure}/
    └── MsAuthApplicationTests.java
```

## Paquetes y convenciones observadas

- Dominio y DTO conservan términos españoles (`Usuario`, `Rol`, `Permiso`) mientras puertos/servicios alternan inglés y español. La próxima funcionalidad debe seguir el paquete pertinente; normalizar nombres requiere cambio separado.
- Casos de uso actuales están repartidos entre `application.usecase` (por capacidad) y `application.service` (servicios). Los contratos entrantes y salientes están en `application.port.in/out`.
- Nuevos contratos de entrada: `application.port.in`; implementación: usar organización funcional existente y documentar el motivo si se crea una nueva convención.
- Puertos de persistencia/servicios externos: `application.port.out`; adaptadores concretos: `infrastructure.drivenadapters`.
- Controllers y DTO HTTP: `infrastructure.entrypoints.reactiveweb`; mapeo de entrada/salida en `mapper`.
- Modelos de filas R2DBC: `drivenadapters.postgres.entity`; repositorios Spring Data y adaptadores de puertos bajo `repository` y `adapter`; conversiones en `mapper`.
- Configuración Spring: `infrastructure.configuration` / `helpers.security`; propiedades en records anotados.
- Pruebas reflejan dominio, aplicación e infraestructura bajo `src/test/java`.

El árbol omite archivos individuales repetitivos; para inventario actualizado usar `rg --files ms-auth/src`.
