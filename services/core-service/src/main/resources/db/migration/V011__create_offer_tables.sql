-- Offer module (SRS 1.8). As everywhere: no foreign keys to tables of other modules.

-- BRULE-18: a sent offer reserves one opening; hired_count + reserved_count never exceeds positions_count
ALTER TABLE jobs ADD COLUMN reserved_count INTEGER NOT NULL DEFAULT 0;

CREATE TABLE offers (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    application_id BIGINT NOT NULL,
    job_id BIGINT NOT NULL,
    version_no INTEGER NOT NULL,
    base_salary NUMERIC(15, 2),
    currency VARCHAR(3),
    start_date DATE,
    validity_days INTEGER,
    candidate_notes VARCHAR(2000),
    internal_notes VARCHAR(2000),
    status VARCHAR(30) NOT NULL,
    submission INTEGER NOT NULL DEFAULT 0,
    sent_at TIMESTAMPTZ,
    expires_at TIMESTAMPTZ,
    closed_at TIMESTAMPTZ,
    close_reason VARCHAR(2000),
    version INTEGER NOT NULL DEFAULT 0,

    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by VARCHAR(255),
    updated_by VARCHAR(255),

    -- BRULE-16: two offers created at the same moment get the same number, so only one is saved
    CONSTRAINT uq_offers_application_version UNIQUE (application_id, version_no)
);

CREATE INDEX idx_offers_status_expires_at ON offers (status, expires_at);

CREATE TABLE offer_approvals (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    offer_id BIGINT NOT NULL,
    submission INTEGER NOT NULL,
    approval_level INTEGER NOT NULL,
    approver_role VARCHAR(30) NOT NULL,
    approver_user_id BIGINT,
    approver_name VARCHAR(255),
    approver_email VARCHAR(255),
    reason VARCHAR(255) NOT NULL,
    requested_at TIMESTAMPTZ,
    reminded_at TIMESTAMPTZ,
    approved BOOLEAN,
    decision_comment VARCHAR(2000),
    decided_at TIMESTAMPTZ,

    CONSTRAINT uq_offer_approvals_level UNIQUE (offer_id, submission, approval_level),
    CONSTRAINT fk_offer_approvals_offer FOREIGN KEY (offer_id) REFERENCES offers (id)
);

CREATE INDEX idx_offer_approvals_approver ON offer_approvals (approver_user_id);

-- Audit trail
CREATE TABLE offer_transitions (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    offer_id BIGINT NOT NULL,
    from_status VARCHAR(30),
    to_status VARCHAR(30) NOT NULL,
    note VARCHAR(2000),
    moved_by VARCHAR(255),
    moved_at TIMESTAMPTZ NOT NULL,

    CONSTRAINT fk_offer_transitions_offer FOREIGN KEY (offer_id) REFERENCES offers (id)
);

CREATE INDEX idx_offer_transitions_offer ON offer_transitions (offer_id);

-- BRULE-20: only the hash of a link token is stored. approval_id is NULL for the candidate's link.
CREATE TABLE offer_links (
    token_hash VARCHAR(64) PRIMARY KEY,
    offer_id BIGINT NOT NULL,
    approval_id BIGINT,
    created_at TIMESTAMPTZ NOT NULL,

    CONSTRAINT fk_offer_links_offer FOREIGN KEY (offer_id) REFERENCES offers (id),
    CONSTRAINT fk_offer_links_approval FOREIGN KEY (approval_id) REFERENCES offer_approvals (id)
);

-- UC-04.7: one row, plus the salary limit per currency
CREATE TABLE offer_policy (
    id INTEGER PRIMARY KEY,
    hr_director_email VARCHAR(255),
    default_validity_days INTEGER NOT NULL
);

INSERT INTO offer_policy (id, default_validity_days) VALUES (1, 5);

CREATE TABLE offer_salary_limits (
    currency VARCHAR(3) PRIMARY KEY,
    max_salary NUMERIC(15, 2) NOT NULL
);

CREATE TABLE offer_policy_changes (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    old_value VARCHAR(1000) NOT NULL,
    new_value VARCHAR(1000) NOT NULL,
    changed_by VARCHAR(255) NOT NULL,
    changed_at TIMESTAMPTZ NOT NULL
);
