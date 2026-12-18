CREATE TABLE auth_account_protection (
    user_id BIGINT PRIMARY KEY REFERENCES usuario(id) ON DELETE CASCADE,
    failed_attempts INTEGER NOT NULL DEFAULT 0,
    locked_until TIMESTAMPTZ,
    updated_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT ck_auth_account_failed_attempts CHECK (failed_attempts >= 0)
);
