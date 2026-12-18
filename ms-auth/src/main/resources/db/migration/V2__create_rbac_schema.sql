-- RBAC persistence. Role and assignment history is retained; no cascade deletes are used.
CREATE TABLE IF NOT EXISTS rol (
    id BIGSERIAL PRIMARY KEY,
    nombre VARCHAR(150) NOT NULL,
    code VARCHAR(100),
    descripcion VARCHAR(500),
    activo BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);

ALTER TABLE rol ADD COLUMN IF NOT EXISTS code VARCHAR(100);
ALTER TABLE rol ADD COLUMN IF NOT EXISTS descripcion VARCHAR(500);
ALTER TABLE rol ADD COLUMN IF NOT EXISTS activo BOOLEAN NOT NULL DEFAULT TRUE;
ALTER TABLE rol ADD COLUMN IF NOT EXISTS created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP;
ALTER TABLE rol ADD COLUMN IF NOT EXISTS updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP;

-- Backfill legacy role names to deterministic stable codes. Disambiguate normalized duplicates by id.
WITH candidates AS (
    SELECT id,
           COALESCE(NULLIF(trim(both '_' from regexp_replace(upper(btrim(nombre)), '[^A-Z0-9]+', '_', 'g')), ''), 'ROLE') AS base_code
    FROM rol WHERE code IS NULL
), duplicates AS (
    SELECT base_code FROM candidates GROUP BY base_code HAVING count(*) > 1
)
UPDATE rol r SET code = CASE WHEN d.base_code IS NULL THEN left(c.base_code, 100)
                              ELSE left(c.base_code, 85) || '_' || r.id::text END
FROM candidates c LEFT JOIN duplicates d ON d.base_code = c.base_code
WHERE r.id = c.id;

ALTER TABLE rol ALTER COLUMN code SET NOT NULL;
ALTER TABLE rol ALTER COLUMN nombre TYPE VARCHAR(150);
CREATE UNIQUE INDEX IF NOT EXISTS uq_rol_code ON rol(code);
CREATE INDEX IF NOT EXISTS ix_rol_active_code ON rol(activo, code);
DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conrelid='rol'::regclass AND conname='ck_rol_code_format') THEN
        ALTER TABLE rol ADD CONSTRAINT ck_rol_code_format CHECK (code ~ '^[A-Z][A-Z0-9]*(_[A-Z0-9]+)*$');
    END IF;
END $$;

CREATE TABLE IF NOT EXISTS permiso (
    id BIGSERIAL PRIMARY KEY,
    code VARCHAR(100) NOT NULL,
    nombre VARCHAR(150) NOT NULL,
    descripcion VARCHAR(500),
    activo BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_permiso_code UNIQUE (code),
    CONSTRAINT ck_permiso_code_format CHECK (code ~ '^[A-Z][A-Z0-9]*(_[A-Z0-9]+)*$')
);
CREATE INDEX IF NOT EXISTS ix_permiso_active_code ON permiso(activo, code);

CREATE TABLE IF NOT EXISTS usuario_rol (
    id BIGSERIAL PRIMARY KEY,
    usuario_id BIGINT NOT NULL,
    rol_id BIGINT NOT NULL,
    CONSTRAINT uq_usuario_rol_pair UNIQUE (usuario_id, rol_id),
    CONSTRAINT fk_usuario_rol_usuario FOREIGN KEY (usuario_id) REFERENCES usuario(id) ON DELETE RESTRICT,
    CONSTRAINT fk_usuario_rol_rol FOREIGN KEY (rol_id) REFERENCES rol(id) ON DELETE RESTRICT
);
-- Upgrade legacy assignment tables if present, then enforce the same integrity guarantees.
ALTER TABLE usuario_rol ADD COLUMN IF NOT EXISTS usuario_id BIGINT;
ALTER TABLE usuario_rol ADD COLUMN IF NOT EXISTS rol_id BIGINT;
DO $$
BEGIN
    IF EXISTS (SELECT 1 FROM usuario_rol WHERE usuario_id IS NULL OR rol_id IS NULL) THEN
        RAISE EXCEPTION 'RBAC migration stopped: usuario_rol contains null relationship keys';
    END IF;
    ALTER TABLE usuario_rol ALTER COLUMN usuario_id SET NOT NULL;
    ALTER TABLE usuario_rol ALTER COLUMN rol_id SET NOT NULL;
    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conrelid='usuario_rol'::regclass AND conname='fk_usuario_rol_usuario') THEN
        ALTER TABLE usuario_rol ADD CONSTRAINT fk_usuario_rol_usuario FOREIGN KEY (usuario_id) REFERENCES usuario(id) ON DELETE RESTRICT;
    END IF;
    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conrelid='usuario_rol'::regclass AND conname='fk_usuario_rol_rol') THEN
        ALTER TABLE usuario_rol ADD CONSTRAINT fk_usuario_rol_rol FOREIGN KEY (rol_id) REFERENCES rol(id) ON DELETE RESTRICT;
    END IF;
END $$;
CREATE UNIQUE INDEX IF NOT EXISTS uq_usuario_rol_pair ON usuario_rol(usuario_id, rol_id);
CREATE INDEX IF NOT EXISTS ix_usuario_rol_role_user ON usuario_rol(rol_id, usuario_id);
CREATE TABLE IF NOT EXISTS rol_permiso (
    id BIGSERIAL PRIMARY KEY,
    rol_id BIGINT NOT NULL,
    permiso_id BIGINT NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_rol_permiso_pair UNIQUE (rol_id, permiso_id),
    CONSTRAINT fk_rol_permiso_rol FOREIGN KEY (rol_id) REFERENCES rol(id) ON DELETE RESTRICT,
    CONSTRAINT fk_rol_permiso_permiso FOREIGN KEY (permiso_id) REFERENCES permiso(id) ON DELETE RESTRICT
);
CREATE UNIQUE INDEX IF NOT EXISTS uq_rol_permiso_pair ON rol_permiso(rol_id, permiso_id);
CREATE INDEX IF NOT EXISTS ix_rol_permiso_permission_role ON rol_permiso(permiso_id, rol_id);
