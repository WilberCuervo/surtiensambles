CREATE TABLE auth_session (
    id UUID PRIMARY KEY,
    user_id BIGINT NOT NULL,
    status VARCHAR(16) NOT NULL DEFAULT 'ACTIVE',
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    expires_at TIMESTAMPTZ NOT NULL,
    last_activity_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    revoked_at TIMESTAMPTZ,
    revocation_reason VARCHAR(32),
    CONSTRAINT fk_auth_session_user FOREIGN KEY (user_id) REFERENCES usuario(id) ON DELETE RESTRICT,
    CONSTRAINT ck_auth_session_status CHECK (status IN ('ACTIVE', 'REVOKED', 'EXPIRED')),
    CONSTRAINT ck_auth_session_dates CHECK (expires_at > created_at),
    CONSTRAINT ck_auth_session_revocation CHECK (
        (status = 'REVOKED' AND revoked_at IS NOT NULL AND revocation_reason IS NOT NULL
            AND revocation_reason IN ('LOGOUT', 'USER_REQUEST', 'REFRESH_TOKEN_REUSE', 'ACCOUNT_INELIGIBLE'))
        OR (status <> 'REVOKED' AND revoked_at IS NULL AND revocation_reason IS NULL)
    )
);
CREATE INDEX ix_auth_session_user_created ON auth_session(user_id, created_at DESC);
CREATE INDEX ix_auth_session_user_active_expiry ON auth_session(user_id, expires_at) WHERE status = 'ACTIVE';

CREATE TABLE auth_refresh_token (
    token_hash VARCHAR(64) PRIMARY KEY,
    session_id UUID NOT NULL,
    family_id UUID NOT NULL,
    status VARCHAR(16) NOT NULL DEFAULT 'ACTIVE',
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    expires_at TIMESTAMPTZ NOT NULL,
    consumed_at TIMESTAMPTZ,
    revoked_at TIMESTAMPTZ,
    replaced_by_hash VARCHAR(64),
    CONSTRAINT fk_auth_refresh_session FOREIGN KEY (session_id) REFERENCES auth_session(id) ON DELETE RESTRICT,
    CONSTRAINT fk_auth_refresh_replacement FOREIGN KEY (replaced_by_hash)
        REFERENCES auth_refresh_token(token_hash) DEFERRABLE INITIALLY DEFERRED,
    CONSTRAINT ck_auth_refresh_hash CHECK (token_hash ~ '^[0-9a-f]{64}$'),
    CONSTRAINT ck_auth_refresh_replacement_hash CHECK (replaced_by_hash IS NULL OR replaced_by_hash ~ '^[0-9a-f]{64}$'),
    CONSTRAINT ck_auth_refresh_status CHECK (status IN ('ACTIVE', 'CONSUMED', 'REVOKED', 'EXPIRED')),
    CONSTRAINT ck_auth_refresh_dates CHECK (expires_at > created_at),
    CONSTRAINT ck_auth_refresh_state_timestamps CHECK (
        (status = 'CONSUMED' AND consumed_at IS NOT NULL AND replaced_by_hash IS NOT NULL AND revoked_at IS NULL)
        OR (status = 'REVOKED' AND consumed_at IS NULL AND replaced_by_hash IS NULL AND revoked_at IS NOT NULL)
        OR (status IN ('ACTIVE', 'EXPIRED') AND consumed_at IS NULL AND replaced_by_hash IS NULL AND revoked_at IS NULL)
    )
);
CREATE INDEX ix_auth_refresh_session ON auth_refresh_token(session_id, status);
CREATE INDEX ix_auth_refresh_family ON auth_refresh_token(family_id, status);
