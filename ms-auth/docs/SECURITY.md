# Seguridad

## Autenticación y autorización

Spring Security WebFlux permite rutas explícitas de registro/login/refresh, recuperación/reset, verificación de correo y MFA; el resto exige autenticación. RBAC usa códigos de permiso en `@PreAuthorize`. Ver matriz en `API_REFERENCE.md`. El token es validado por `JwtService` con RS256 y verifica firma, algoritmo, issuer, audience, timestamps, subject, JTI y claim de permisos.

## Claves y secretos

`JWT_PRIVATE_KEY_BASE64` representa DER PKCS#8 privado y `JWT_PUBLIC_KEY_BASE64` DER X.509 público; la aplicación valida RSA ≥2048 bits y pareja. Inyectar por secret manager/entorno. Rotación, custodia y distribución no están automatizadas por el repositorio. Nunca registrar valores. En despliegue usar solo variables documentadas; no leer, copiar ni publicar `.env`.

## Contraseñas, tokens, sesiones

BCrypt adapter; JWT de acceso con TTL limitado a 15 minutos; refresh tokens con hash/digest, rotación y sesiones revocables según migraciones y casos de uso. Recuperación devuelve texto neutral para reducir enumeración, pero la entrega de reset usa `UnavailablePasswordResetNotificationAdapter`, por tanto no está operativa hasta integrar entrega real. MFA OTP está deshabilitado por defecto y requiere `OTP_PEPPER` secreto (mínimo operativo descrito en documentación existente), además de SMTP. No se identificó MFA SMS.

## Riesgos / límites visibles

- La rotación de claves JWT y coordinación con servicios consumidores quedan fuera del código inspeccionado.
- La verificación local de JWT no implica revocación inmediata de tokens de acceso ya emitidos.
- Sin SMTP configurado no existe entrega; el adapter de recuperación falla cerrado.
- MFA es opt-in por configuración y debe validarse extremo a extremo antes de activarse.
- No se identificó rate limiting perimetral ni política de bloqueo por intentos implementada.
- Revalidar autorización y el payload de errores del filtro junto con pruebas de seguridad API.
- `application.yaml` requiere variables de DB/JWT; nunca imprimir contenido local secreto.

Auditoría disponible vía adapter SLF4J, sin persistencia durable confirmada. No se ejecutó análisis de vulnerabilidades ni pruebas en esta tarea.
