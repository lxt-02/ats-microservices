-- Candidate accounts with email and password (UC-01.7 - UC-01.10): verified email flag, one-time email links
-- and login lockout (NFR-SEC-03).

ALTER TABLE users ADD COLUMN email_verified_at TIMESTAMPTZ;

-- Staff accounts are created by an admin and social logins come with a verified email
UPDATE users SET email_verified_at = created_at
 WHERE email_verified_at IS NULL AND (auth_provider <> 'LOCAL' OR role <> 'CANDIDATE');

CREATE TABLE auth_tokens (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    user_id BIGINT NOT NULL,
    purpose VARCHAR(30) NOT NULL,
    token_hash VARCHAR(64) NOT NULL,
    expires_at TIMESTAMPTZ NOT NULL,
    used_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT uq_auth_tokens_hash UNIQUE (token_hash),
    CONSTRAINT fk_auth_tokens_user FOREIGN KEY (user_id) REFERENCES users (id)
);

CREATE INDEX idx_auth_tokens_user ON auth_tokens (user_id, purpose);

CREATE TABLE login_lockouts (
    user_id BIGINT PRIMARY KEY,
    failed_attempts INTEGER NOT NULL DEFAULT 0,
    locked_until TIMESTAMPTZ,
    last_failed_at TIMESTAMPTZ,

    CONSTRAINT fk_login_lockouts_user FOREIGN KEY (user_id) REFERENCES users (id)
);
