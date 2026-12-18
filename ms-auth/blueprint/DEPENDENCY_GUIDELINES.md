# Guía de dependencias

## Observadas en `ms-auth`

Spring Boot parent 3.5.14, Java 21; starters Mail, Actuator, Data R2DBC, Security, Validation, WebFlux; drivers PostgreSQL JDBC + R2DBC; Flyway Core + PostgreSQL; Lombok opcional; Spring Boot Test, Reactor Test, Spring Security Test; JJWT API/impl/Jackson 0.12.6.

## Candidatas generales

WebFlux/Reactor, Validation, Actuator, Data R2DBC, driver PostgreSQL y Flyway solo si el servicio usa ese stack. Spring Security solo si requiere seguridad. JJWT, BCrypt, mail y dependencias de OTP son específicas de autenticación: no añadir por herencia.

## Criterios

Verificar necesidad, mantenimiento/compatibilidad Java y Boot, licencia, superficie de ataque, tamaño, soporte reactivo y alternativas del JDK/Spring. Alinear versiones en BOM/parent cuando sea posible; evitar versiones duplicadas. Registrar decisiones y ejecutar build/tests.

Capas internas: dominio sin librerías de frameworks; aplicación con contratos/mínimas utilidades; adaptadores con drivers/SDK; controladores con bibliotecas HTTP. No introducir dependencia inversa desde domain/application hacia infrastructure.

## Posibles módulos compartidos (a evaluar)

Manejo de errores web genérico, convenciones de correlación, test utilities y convenciones de observabilidad podrían ser compartibles tras comparar consumidores y versionado. JWT/password/roles/usuarios pertenecen a `ms-auth`; no extraer ni replicar aún. No crear librería compartida como parte del blueprint.
