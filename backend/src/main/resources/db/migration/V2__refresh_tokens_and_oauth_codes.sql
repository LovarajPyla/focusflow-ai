-- Rotating refresh token sessions and single-use OAuth login exchange codes.

CREATE TABLE IF NOT EXISTS refresh_tokens (
    id varchar(255) PRIMARY KEY,
    token_hash varchar(64) NOT NULL UNIQUE,
    user_id varchar(255) NOT NULL,
    family_id varchar(255) NOT NULL,
    created_at timestamptz NOT NULL,
    expires_at timestamptz NOT NULL,
    revoked_at timestamptz,
    replaced_by_hash varchar(64)
);

CREATE INDEX IF NOT EXISTS idx_refresh_tokens_user ON refresh_tokens (user_id);
CREATE INDEX IF NOT EXISTS idx_refresh_tokens_family ON refresh_tokens (family_id);

CREATE TABLE IF NOT EXISTS oauth_login_codes (
    id varchar(255) PRIMARY KEY,
    code_hash varchar(64) NOT NULL UNIQUE,
    user_id varchar(255) NOT NULL,
    expires_at timestamptz NOT NULL,
    used_at timestamptz
);

CREATE INDEX IF NOT EXISTS idx_oauth_login_codes_expires ON oauth_login_codes (expires_at);
