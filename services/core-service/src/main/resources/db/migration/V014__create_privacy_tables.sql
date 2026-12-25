-- Privacy module (SRS 3.11, UC-01.14, UC-04.9, BRULE-26 to BRULE-29): notices, consents, data requests, retention

CREATE TABLE privacy_notices (
    version VARCHAR(20) PRIMARY KEY,
    content TEXT NOT NULL,
    published_at TIMESTAMPTZ NOT NULL,
    published_by VARCHAR(255) NOT NULL
);

INSERT INTO privacy_notices (version, content, published_at, published_by) VALUES
    ('1.0', 'We use the data in your application only to assess it and to contact you about it. You can ask for a copy or the erasure of your data at any time on the page "My personal data".',
     CURRENT_TIMESTAMP, 'system');

-- purpose: RECRUITMENT (needed for every application) or TALENT_POOL. Kept after an erasure, without identity.
CREATE TABLE candidate_consents (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    candidate_id BIGINT NOT NULL,
    purpose VARCHAR(20) NOT NULL,
    notice_version VARCHAR(20) NOT NULL,
    given_by VARCHAR(255) NOT NULL,
    given_at TIMESTAMPTZ NOT NULL,
    withdrawn_at TIMESTAMPTZ,

    CONSTRAINT fk_candidate_consents_notice FOREIGN KEY (notice_version) REFERENCES privacy_notices (version)
);

CREATE INDEX idx_candidate_consents_candidate ON candidate_consents (candidate_id, purpose);

-- One row. Nobody is erased for retention earlier than the full period after retention_since, so candidates from
-- before this migration are not erased in the first night.
CREATE TABLE privacy_settings (
    id INTEGER PRIMARY KEY,
    days_without_consent INTEGER NOT NULL,
    talent_pool_months INTEGER NOT NULL,
    request_due_days INTEGER NOT NULL,
    retention_since TIMESTAMPTZ NOT NULL
);

INSERT INTO privacy_settings (id, days_without_consent, talent_pool_months, request_due_days, retention_since)
VALUES (1, 30, 12, 20, CURRENT_TIMESTAMP);

CREATE TABLE privacy_settings_changes (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    old_value VARCHAR(500) NOT NULL,
    new_value VARCHAR(500) NOT NULL,
    changed_by VARCHAR(255) NOT NULL,
    changed_at TIMESTAMPTZ NOT NULL
);

-- One-time link to "My personal data"; only the hash of the token is stored. Removed after it has expired.
CREATE TABLE privacy_links (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    email VARCHAR(255) NOT NULL,
    token_hash VARCHAR(64),
    created_at TIMESTAMPTZ NOT NULL,
    expires_at TIMESTAMPTZ NOT NULL,

    CONSTRAINT uq_privacy_links_token UNIQUE (token_hash)
);

CREATE INDEX idx_privacy_links_email ON privacy_links (email);

-- email is only kept until the last email has been sent
CREATE TABLE privacy_requests (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    request_type VARCHAR(20) NOT NULL,
    status VARCHAR(30) NOT NULL,
    email VARCHAR(255),
    created_at TIMESTAMPTZ NOT NULL,
    due_at TIMESTAMPTZ NOT NULL,
    finished_at TIMESTAMPTZ,
    finished_by VARCHAR(255),
    refusal_reason VARCHAR(1000),
    alerted_at TIMESTAMPTZ
);

CREATE INDEX idx_privacy_requests_status ON privacy_requests (status, created_at);

CREATE TABLE privacy_request_candidates (
    request_id BIGINT NOT NULL,
    candidate_id BIGINT NOT NULL,

    CONSTRAINT pk_privacy_request_candidates PRIMARY KEY (request_id, candidate_id),
    CONSTRAINT fk_privacy_request_candidates_request FOREIGN KEY (request_id) REFERENCES privacy_requests (id)
);

-- What each service still has to erase
CREATE TABLE privacy_request_steps (
    request_id BIGINT NOT NULL,
    service_name VARCHAR(30) NOT NULL,
    confirmed_at TIMESTAMPTZ,

    CONSTRAINT pk_privacy_request_steps PRIMARY KEY (request_id, service_name),
    CONSTRAINT fk_privacy_request_steps_request FOREIGN KEY (request_id) REFERENCES privacy_requests (id)
);

ALTER TABLE candidates ADD COLUMN erased_at TIMESTAMPTZ;
