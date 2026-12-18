# Arquitectura frontend MVP de Surtiensambles

## Estado y alcance

El frontend es una aplicación Angular 19 standalone. El MVP expone únicamente autenticación, MFA cuando `ms-auth` lo exija y un dashboard protegido. Los módulos heredados de Embargos permanecen en el árbol como código histórico, pero no forman parte de las rutas ni de la navegación del MVP.

La estructura activa queda separada en:

- `core/auth`: puerto de autenticación, adaptador HTTP, estado de sesión y modelos.
- `core/guards` y `core/interceptors`: protección de navegación y de llamadas HTTP.
- `features/auth`: pantallas de inicio de sesión y MFA.
- `features/dashboard`: información de sesión de solo lectura.
- `layout`: contenedor autenticado y navegación mínima.

Los componentes no construyen URLs ni conocen si la comunicación es directa o pasa por un gateway. Dependen de `AuthService`; éste usa el puerto inyectado y el adaptador HTTP forma las rutas a partir de la configuración de ambiente.

## Seguridad

El access token se mantiene sólo en memoria. El refresh token se conserva en `sessionStorage` porque el contrato actual lo devuelve en el cuerpo y no ofrece una cookie HttpOnly. Esto reduce la persistencia frente a `localStorage`, pero no elimina el riesgo XSS: la evolución recomendada es que `ms-auth` entregue el refresh token como cookie `HttpOnly`, `Secure` y `SameSite` apropiada.

El interceptor añade `Authorization: Bearer` sólo a solicitudes protegidas, excluye login/refresh/MFA y coordina una única renovación concurrente. Cada solicitud se reintenta como máximo una vez; un refresh fallido limpia la sesión y redirige al login. Las claims de JWT sólo sirven para presentar información de UX: el backend conserva la autorización efectiva.

## Límites

La verificación criptográfica del JWT y la autorización son responsabilidad de los servicios backend. El cliente consulta y presenta roles o permisos únicamente si `ms-auth` los devuelve, sin inventar permisos ni módulos de negocio.
