# Plantilla arquitectónica de microservicio

Guía abstracta, derivada de la estructura presente de `ms-auth`. Reemplaza nombre, modelo y contratos por los del dominio destino; no copies entidades, DTO ni casos de uso de autenticación salvo requerimiento explícito.

```text
service/
├── pom.xml
├── src/main/java/<group>/<service>/
│   ├── domain/{model,valueobject,exception}/
│   ├── application/{port/in,port/out,usecase,model}/
│   └── infrastructure/
│       ├── entrypoints/reactiveweb/{controller,dto,mapper,exception}/
│       ├── drivenadapters/<technology>/{adapter,entity,repository,mapper}/
│       └── configuration/
├── src/main/resources/{application.yaml,db/migration/}
├── src/test/java/<group>/<service>/{domain,application,infrastructure}/
├── docs/
├── Dockerfile
└── docker-compose.yml (solo cuando sea parte del alcance)
```

- **Dominio:** conceptos y reglas del negocio independiente de frameworks.
- **Aplicación:** caso de uso por intención; puertos de entrada/salida como contratos.
- **Adaptadores de entrada:** HTTP/colas según necesidad; validación de transporte y DTO.
- **Adaptadores de salida:** persistencia, integraciones, reloj u otros servicios.
- **Persistencia:** mapea esquema a modelos internos; migraciones versionadas e inmutables ya aplicadas.
- **Errores:** tipos de aplicación/dominio mapeados a respuestas sin detalles internos.
- **Configuración:** wiring Spring y configuración externa, secretos por secret manager/env.
- **Pruebas:** dominio y casos sin infraestructura; integración para adaptadores/contratos reales.
- **Despliegue:** build reproducible, health checks/config explícita y guía por entorno.

Reutilizable: organización por límites, puertos, DTO separados, composición por configuración, validación, manejo centralizado de errores, pruebas por capa, configuración externa. Específico de `ms-auth`: JWT, BCrypt, refresh/session, MFA/OTP, verificación email, tablas Usuario/Rol/Permiso y sus APIs. Nunca los incluyas por defecto.
