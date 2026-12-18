CREATE TABLE auth_mfa_challenge (
    id UUID PRIMARY KEY,
    user_id BIGINT NOT NULL REFERENCES usuario(id) ON DELETE RESTRICT,
    otp_hash CHAR(64) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL,
    expires_at TIMESTAMPTZ NOT NULL,
    attempts INTEGER NOT NULL DEFAULT 0,
    resend_count INTEGER NOT NULL DEFAULT 0,
    consumed_at TIMESTAMPTZ,
    CONSTRAINT ck_mfa_hash CHECK (otp_hash ~ '^[0-9a-f]{64}$'),
    CONSTRAINT ck_mfa_dates CHECK (expires_at > created_at),
    CONSTRAINT ck_mfa_attempts CHECK (attempts >= 0 AND resend_count >= 0)
);
CREATE INDEX ix_mfa_user_created ON auth_mfa_challenge(user_id, created_at DESC);
CREATE INDEX ix_mfa_expiry ON auth_mfa_challenge(expires_at) WHERE consumed_at IS NULL;

CREATE TABLE email_verification_token (
    token_hash CHAR(64) PRIMARY KEY,
    user_id BIGINT NOT NULL REFERENCES usuario(id) ON DELETE RESTRICT,
    created_at TIMESTAMPTZ NOT NULL,
    expires_at TIMESTAMPTZ NOT NULL,
    consumed_at TIMESTAMPTZ,
    CONSTRAINT ck_email_verification_hash CHECK (token_hash ~ '^[0-9a-f]{64}$'),
    CONSTRAINT ck_email_verification_dates CHECK (expires_at > created_at)
);
CREATE INDEX ix_email_verification_user ON email_verification_token(user_id, created_at DESC);
