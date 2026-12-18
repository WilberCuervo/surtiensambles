# Migración de autenticación al API Gateway

La aplicación se cambia de conexión directa a Gateway mediante un reemplazo de archivo de ambiente Angular. `AuthService`, formularios, guard, interceptor y adaptador no contienen host, puerto ni prefijo del gateway.

## Configuraciones

- `development`: conexión directa a `ms-auth` (`http://localhost:8081/api/auth`).
- `gateway`: requiere establecer `authApiUrl` con la URL y el prefijo reales publicados por el Gateway.
- `production`: igual requisito, usando la URL pública productiva del Gateway.

El proyecto no contiene un Gateway ni un enrutamiento que permita confirmar todavía su host o el prefijo de autenticación. Por seguridad no se inventa una ruta. Los perfiles gateway y producción quedan deliberadamente sin URL operativa hasta recibir el contrato de enrutamiento.

## Pasos de activación

1. Confirmar la ruta publicada por Gateway hacia `/api/auth` y sus reglas CORS/cookies.
2. Asignar esa URL completa a `authApiUrl` en el ambiente correspondiente.
3. Ejecutar `npm run start:gateway` para desarrollo, o el build de producción para despliegue.
4. Validar login, refresh rotativo, MFA, profile y logout a través de Gateway.

No se debe cambiar código de autenticación para esta migración. Si Gateway transforma el contrato HTTP o los cuerpos de token, eso sería un cambio de contrato que requiere un adaptador específico y una nueva evaluación de seguridad.
