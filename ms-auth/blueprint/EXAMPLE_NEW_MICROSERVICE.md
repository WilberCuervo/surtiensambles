# Ejemplo documental: catálogo de ubicaciones

Ejemplo genérico para ilustrar el proceso; no crea otro servicio ni define requisito real.

## Parámetros de entrada

- Nombre: `ms-location-catalog` (ilustrativo).
- Dominio: catálogo de ubicaciones operativas.
- Responsabilidad: administrar ubicaciones y consultar por identificador/código.
- Exclusiones: no usuarios, autenticación, roles o sesiones.
- Entidades: `Location(id, code, name, status)`; reglas de unicidad y estados deben ser confirmadas por negocio.
- API candidata: POST/GET `/api/locations`, GET `/api/locations/{id}`; contrato solo se aprueba si los requisitos lo requieren.
- Persistencia: PostgreSQL/Flyway si lo confirma la plataforma y los requisitos.
- Integraciones: ninguna especificada.
- Seguridad: definir con propietario; no heredar esquema de permisos de `ms-auth`.

## Estructura esperada

`domain/model/Location`; `application/port/in` para create/list/get; `application/port/out/LocationRepository`; `application/usecase`; `infrastructure/entrypoints/reactiveweb` controller/DTO/mapper; `infrastructure/drivenadapters/postgres` adapter/entity/repository/mapper; migrations, tests por capa y docs. Solo crear lo requerido.

## Tareas / orden

1. Orquestador confirma reglas, exclusiones y criterios.
2. Arquitecto define límites, API/puerto y decisiones.
3. Backend + Database acuerdan modelo y contratos; luego implementación coordinada.
4. Security especifica controles si aplica; DevOps configura runtime después de stack aprobado.
5. Testing define casos desde reglas; integra cuando endpoints y persistencia existan.
6. Documentation registra lo implementado y estado de decisiones.

Puede prepararse en paralelo la documentación y pruebas de dominio cuando los contratos estén estables. Cambios al mismo DTO, migración o archivo Compose se secuencian.

## Validación y entregables

- Reglas de identificador/código/estado probadas según decisiones de negocio.
- Contratos responden estados/errores acordados y validación de request.
- Migración probada en PostgreSQL aislado, índices y restricciones verificados.
- Build y pruebas ejecutados con resultado reportado; no se asume que pasaron.
- Configuración y despliegue documentados sin secretos.
- Entrega: código, migración, tests, API/architecture docs, decisión y reporte de riesgos.

El ejemplo no afirma que la API propuesta esté implementada ni que las reglas de catálogo sean aprobadas.
