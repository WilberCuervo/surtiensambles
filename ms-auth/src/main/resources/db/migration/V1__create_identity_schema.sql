-- Identity schema. Existing usuario.id values remain bigint to preserve current JWT and role references.
-- Existing credentials are migrated only when they are valid BCrypt hashes.
DO $$
BEGIN
    IF to_regclass(current_schema() || '.usuario') IS NULL THEN
        CREATE TABLE usuario (
            id BIGSERIAL PRIMARY KEY,
            username VARCHAR(100) NOT NULL,
            email VARCHAR(254) NOT NULL,
            status VARCHAR(32) NOT NULL DEFAULT 'ACTIVE',
            email_verified_at TIMESTAMPTZ NULL,
            created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
            updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
        );
    ELSE
        ALTER TABLE usuario ADD COLUMN IF NOT EXISTS username VARCHAR(100);
        ALTER TABLE usuario ADD COLUMN IF NOT EXISTS email VARCHAR(254);
        ALTER TABLE usuario ADD COLUMN IF NOT EXISTS status VARCHAR(32);
        ALTER TABLE usuario ADD COLUMN IF NOT EXISTS email_verified_at TIMESTAMPTZ;
        ALTER TABLE usuario ADD COLUMN IF NOT EXISTS created_at TIMESTAMPTZ;
        ALTER TABLE usuario ADD COLUMN IF NOT EXISTS updated_at TIMESTAMPTZ;

        IF EXISTS (
            SELECT 1 FROM information_schema.columns
            WHERE table_schema = current_schema() AND table_name = 'usuario' AND column_name = 'activo'
        ) THEN
            EXECUTE 'UPDATE usuario SET status = CASE WHEN activo IS FALSE THEN ''DISABLED'' ELSE ''ACTIVE'' END WHERE status IS NULL';
        END IF;

        UPDATE usuario SET status = 'ACTIVE' WHERE status IS NULL;
        UPDATE usuario SET created_at = CURRENT_TIMESTAMP WHERE created_at IS NULL;
        UPDATE usuario SET updated_at = CURRENT_TIMESTAMP WHERE updated_at IS NULL;
    END IF;

    IF EXISTS (
        SELECT 1 FROM usuario
        WHERE username IS NULL OR email IS NULL OR btrim(username) = '' OR btrim(email) = ''
    ) THEN
        RAISE EXCEPTION 'Identity migration stopped: usuario contains missing username or email';
    END IF;

    IF EXISTS (
        SELECT lower(btrim(username)) FROM usuario
        GROUP BY lower(btrim(username)) HAVING count(*) > 1
    ) OR EXISTS (
        SELECT lower(btrim(email)) FROM usuario
        GROUP BY lower(btrim(email)) HAVING count(*) > 1
    ) THEN
        RAISE EXCEPTION 'Identity migration stopped: normalized username or email values are not unique';
    END IF;

    UPDATE usuario SET username = lower(btrim(username)), email = lower(btrim(email));
    UPDATE usuario SET status = 'ACTIVE' WHERE status IS NULL;
    UPDATE usuario SET created_at = CURRENT_TIMESTAMP WHERE created_at IS NULL;
    UPDATE usuario SET updated_at = CURRENT_TIMESTAMP WHERE updated_at IS NULL;

    IF NOT EXISTS (
        SELECT 1 FROM pg_constraint
        WHERE conrelid = 'usuario'::regclass AND contype = 'p'
    ) THEN
        ALTER TABLE usuario ADD CONSTRAINT pk_usuario PRIMARY KEY (id);
    END IF;

    ALTER TABLE usuario ALTER COLUMN username SET NOT NULL;
    ALTER TABLE usuario ALTER COLUMN email SET NOT NULL;
    ALTER TABLE usuario ALTER COLUMN status SET DEFAULT 'ACTIVE';
    ALTER TABLE usuario ALTER COLUMN status SET NOT NULL;
    ALTER TABLE usuario ALTER COLUMN created_at SET DEFAULT CURRENT_TIMESTAMP;
    ALTER TABLE usuario ALTER COLUMN created_at SET NOT NULL;
    ALTER TABLE usuario ALTER COLUMN updated_at SET DEFAULT CURRENT_TIMESTAMP;
    ALTER TABLE usuario ALTER COLUMN updated_at SET NOT NULL;

    IF NOT EXISTS (
        SELECT 1 FROM pg_constraint
        WHERE conrelid = 'usuario'::regclass AND conname = 'ck_usuario_status'
    ) THEN
        ALTER TABLE usuario ADD CONSTRAINT ck_usuario_status
            CHECK (status IN ('PENDING_VERIFICATION', 'ACTIVE', 'DISABLED', 'DELETED'));
    END IF;
END $$;

CREATE UNIQUE INDEX IF NOT EXISTS uq_usuario_username_normalized ON usuario (lower(btrim(username)));
CREATE UNIQUE INDEX IF NOT EXISTS uq_usuario_email_normalized ON usuario (lower(btrim(email)));

CREATE TABLE IF NOT EXISTS credential (
    user_id BIGINT PRIMARY KEY,
    password_hash VARCHAR(100) NOT NULL,
    status VARCHAR(32) NOT NULL DEFAULT 'ACTIVE',
    password_changed_at TIMESTAMPTZ NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_credential_usuario FOREIGN KEY (user_id) REFERENCES usuario (id) ON DELETE RESTRICT,
    CONSTRAINT ck_credential_status CHECK (status IN ('ACTIVE', 'RESET_REQUIRED', 'DISABLED'))
);

DO $$
BEGIN
    IF EXISTS (
        SELECT 1 FROM information_schema.columns
        WHERE table_schema = current_schema() AND table_name = 'usuario' AND column_name = 'password'
    ) THEN
        IF EXISTS (
            SELECT 1 FROM usuario
            WHERE password IS NOT NULL
              AND password !~ '^\$2[aby]\$[0-9]{2}\$[./A-Za-z0-9]{53}$'
        ) THEN
            RAISE EXCEPTION 'Identity migration stopped: legacy credentials are not valid BCrypt hashes';
        END IF;

        EXECUTE $copy$
            INSERT INTO credential (user_id, password_hash, status, password_changed_at, created_at, updated_at)
            SELECT id, password, 'ACTIVE', COALESCE(updated_at, CURRENT_TIMESTAMP),
                   COALESCE(created_at, CURRENT_TIMESTAMP), COALESCE(updated_at, CURRENT_TIMESTAMP)
            FROM usuario
            WHERE password IS NOT NULL
            ON CONFLICT (user_id) DO NOTHING
        $copy$;

        ALTER TABLE usuario DROP COLUMN password;
    END IF;

    IF EXISTS (
        SELECT 1 FROM information_schema.columns
        WHERE table_schema = current_schema() AND table_name = 'usuario' AND column_name = 'activo'
    ) THEN
        ALTER TABLE usuario DROP COLUMN activo;
    END IF;
END $$;
