# Pruebas

## Inventario

El proyecto incluye JUnit/Spring Boot Test, Reactor Test y Spring Security Test. Hay pruebas de dominio, casos de uso (login, sesiones, RBAC, recuperación/cambio, MFA, email verification), BCrypt, crypto refresh, JWT, mappers, handler de excepciones, SMTP, arquitectura y una prueba PostgreSQL V5. No se hallaron suites amplias de contrato HTTP/controller para todos los endpoints.

## Ejecución en Windows

```powershell
cd C:\proyectos\gitproyectos\surtiensambles\ms-auth
.\mvnw.cmd test
```

También se puede usar `mvn test` si Maven está instalado. Ejecutar pruebas unitarias selectivas con `.\mvnw.cmd -Dtest=JwtServiceTest test`. No se ejecutó ninguno de estos comandos en esta tarea.

## PostgreSQL y cobertura

`PostgresV5IntegrationTest` requiere PostgreSQL según su configuración concreta; inspeccionar anotaciones/perfil/variables en el archivo antes de ejecutarlo. Docker Compose provee PostgreSQL 17, pero necesita `DB_USER` y `DB_PASSWORD`. Confirmar aislamiento de base de pruebas y nunca apuntar test a datos reales.

Brechas: cobertura de todos los controladores y permisos, fallos/duplicidad/concurrencia de tokens, migración desde variantes reales de esquemas antiguos, flujos SMTP de recuperación y despliegue, rotación de claves, carga/rate limiting. No hay reporte de cobertura verificado.
