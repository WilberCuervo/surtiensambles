# Reglas arquitectónicas

1. Aplicar arquitectura hexagonal: las reglas de negocio no importan infraestructura.
2. Invertir dependencias mediante puertos definidos junto a aplicación/dominio; adaptadores implementan contratos.
3. Mantener dominio libre de Spring, HTTP, R2DBC/JPA y SDK externos.
4. Si el servicio se declara reactivo, mantener el camino completo no bloqueante. No mezclar WebFlux con acceso JDBC/JPA bloqueante sin aislamiento y decisión registrada.
5. Cada caso de uso representa una intención acotada; controlador adapta HTTP, no concentra negocio.
6. Separar DTO de transporte, modelos de persistencia y objetos de dominio; mapear explícitamente.
7. Validar en el borde forma/datos y en dominio invariantes propias del negocio.
8. SOLID y Clean Code son criterios de revisión, no motivo para abstraer sin necesidad.
9. Secretos fuera del código y logs. Definir autenticación/autorización según requisitos explícitos, sin heredar RBAC de `ms-auth` automáticamente.
10. PostgreSQL/Flyway o tecnologías del servicio se eligen por requisito; no copiar infraestructura ciegamente.
11. Mantener límites de microservicio: no leer/modificar bases ajenas ni importar clases de otros servicios.
12. Documentar decisiones de arquitectura, contratos, esquemas y limitaciones; planes antes de cambios significativos.

El entorno de referencia desarrolla Java en Windows y ejecuta Docker/infraestructura en WSL2; cualquier excepción debe acordarse y documentarse.
