CREATE TABLE password_reset_token (
    token_hash VARCHAR(64) PRIMARY KEY,
    user_id BIGINT NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    expires_at TIMESTAMPTZ NOT NULL,
    consumed_at TIMESTAMPTZ,
    CONSTRAINT fk_password_reset_token_user FOREIGN KEY (user_id)
        REFERENCES usuario(id) ON DELETE RESTRICT,
    CONSTRAINT ck_password_reset_token_hash CHECK (token_hash ~ '^[0-9a-f]{64}$'),
    CONSTRAINT ck_password_reset_token_dates CHECK (expires_at > created_at),
    CONSTRAINT ck_password_reset_token_consumed CHECK (consumed_at IS NULL OR consumed_at >= created_at)
);

CREATE INDEX ix_password_reset_token_user_created
    ON password_reset_token(user_id, created_at DESC);
CREATE INDEX ix_password_reset_token_expiry
    ON password_reset_token(expires_at) WHERE consumed_at IS NULL;
