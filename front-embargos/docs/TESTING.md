# Pruebas y validación

## Automatizadas

Ejecutar:

```powershell
npm ci
npm run build -- --configuration development
npm test -- --watch=false --browsers=ChromeHeadless
```

Los tests unitarios deben cubrir: serialización del refresh, reintento único tras 401, limpieza ante refresh fallido, guard de rutas, login MFA/no MFA, validaciones de formulario y logout.

## Manual contra ms-auth

Después de configurar CORS, comprobar con cuentas de prueba no productivas:

1. Carga de login y rechazo de campos vacíos.
2. Login válido y credenciales inválidas.
3. Dashboard inaccesible sin sesión y accesible con sesión.
4. MFA si está habilitado: desafío, código inválido, reenvío y código válido.
5. Expiración de access token y refresh rotativo; refresh inválido debe cerrar la sesión.
6. Cierre de sesión y recarga del navegador.
7. Fallo de red y errores 401/403 sin exponer token ni datos sensibles.

Una compilación Angular no prueba la integración HTTP. Mientras CORS no esté configurado en `ms-auth`, las pruebas manuales directas quedan bloqueadas y no deben declararse exitosas.
