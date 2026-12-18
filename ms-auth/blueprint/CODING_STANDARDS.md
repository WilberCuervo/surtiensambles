# Estándares de desarrollo Java

- Java 21 en el proyecto de referencia; confirmar versión objetivo al iniciar.
- Paquetes en minúscula; clases `UpperCamelCase`, métodos/campos `lowerCamelCase`, constantes `UPPER_SNAKE_CASE`.
- Nombres de dominio precisos; conservar el idioma/convenio ya elegido dentro del servicio y evitar mezclar sin motivo.
- Inyección por constructor; contratos claros y pequeños. No crear interfaces sin límite o variación real.
- DTO de request/response separados del dominio y entidades de persistencia. Mappers explícitos y testeables.
- Validar request con Bean Validation y reglas de negocio en aplicación/dominio. No confiar solo en anotaciones de transporte.
- Errores tipados; mapear a status y mensaje seguro. No devolver stacktrace ni valores sensibles.
- Logs estructurados y con identificador de correlación; nunca credenciales, tokens, OTP o secretos.
- En Reactor evitar `block()` en request path y no ocultar errores con valores predeterminados sin decisión explícita.
- Delimitar transacciones en un caso de uso; usar transacción reactiva para flujos R2DBC coordinados.
- Unit tests para reglas y casos de uso; integración para contratos de adaptador, migración y persistencia.
- Comandos, variables, diagramas y comportamiento descritos en documentación deben existir en código.
- Cambios significativos requieren plan, prueba, revisión de diff y estado Git; no realizar commit sin solicitud.
