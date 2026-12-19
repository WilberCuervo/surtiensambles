-- Uso DBA exclusivo para la primera identidad administrativa verificada de desarrollo local.
-- psql -X -v ON_ERROR_STOP=1 -v bootstrap_user=... -v bootstrap_email=... -f ...
BEGIN;
DO $$
BEGIN
    IF current_database() <> 'surtiensambles_local' OR current_user <> 'surti_local' THEN
        RAISE EXCEPTION 'Bootstrap permitido exclusivamente en la base local documentada';
    END IF;
END $$;
LOCK TABLE usuario, credential, rol, permiso, usuario_rol, rol_permiso IN SHARE ROW EXCLUSIVE MODE;
CREATE TEMP TABLE bootstrap_target ON COMMIT DROP AS
SELECT u.id FROM usuario u JOIN credential c ON c.user_id = u.id
WHERE u.username = :'bootstrap_user' AND u.email = :'bootstrap_email'
  AND u.status = 'ACTIVE' AND u.email_verified_at IS NOT NULL AND c.status = 'ACTIVE';
DO $$
BEGIN
    IF (SELECT count(*) FROM bootstrap_target) <> 1 THEN
        RAISE EXCEPTION 'Se exige una identidad activa y verificada con credencial activa';
    END IF;
    IF EXISTS (SELECT 1 FROM rol) OR EXISTS (SELECT 1 FROM permiso)
       OR EXISTS (SELECT 1 FROM usuario_rol) OR EXISTS (SELECT 1 FROM rol_permiso) THEN
        RAISE EXCEPTION 'RBAC ya inicializado: use la administración API autorizada';
    END IF;
END $$;
INSERT INTO permiso(code, nombre) SELECT code, code FROM unnest(ARRAY[
    'ROLE_READ', 'ROLE_MANAGE', 'PERMISSION_READ', 'PERMISSION_MANAGE', 'USER_READ', 'USER_ROLE_MANAGE'
]) AS code;
INSERT INTO rol(code, nombre, descripcion) VALUES ('LOCAL_ADMIN', 'Administrador local', 'Bootstrap controlado de desarrollo');
INSERT INTO rol_permiso(rol_id, permiso_id)
SELECT r.id, p.id FROM rol r CROSS JOIN permiso p WHERE r.code = 'LOCAL_ADMIN';
INSERT INTO usuario_rol(usuario_id, rol_id)
SELECT t.id, r.id FROM bootstrap_target t CROSS JOIN rol r WHERE r.code = 'LOCAL_ADMIN';
SELECT t.id AS user_id, r.code AS role_code, count(p.id) AS permissions
FROM bootstrap_target t JOIN usuario_rol ur ON ur.usuario_id=t.id
JOIN rol r ON r.id=ur.rol_id JOIN rol_permiso rp ON rp.rol_id=r.id JOIN permiso p ON p.id=rp.permiso_id
GROUP BY t.id, r.code;
COMMIT;
