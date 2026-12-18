# MVP frontend Surtiensambles

## Decisiones aplicadas

La aplicación activa se limita a login, MFA condicional, dashboard y cierre de sesión. Rutas y navegación Embargos (embargos, desembargos, oficios, reiteraciones, traslados y verificaciones) se desconectan del flujo MVP; no se borran durante esta refactorización para preservar el historial hasta que se autorice su retiro.

El login usa formularios reactivos y mensajes de error; el dashboard muestra únicamente identidad y atributos suministrados por el backend, sin módulos de negocio. La navegación autenticada sólo contiene dashboard y cerrar sesión.

## Ejecución

Instale dependencias con `npm ci` y ejecute `npm start` para la conexión directa. Para Gateway utilice el script de configuración gateway después de completar su URL. La configuración directa requiere `ms-auth` en `http://localhost:8081` y una política CORS compatible.

No se incluyen contraseñas, claves ni tokens en el frontend.
