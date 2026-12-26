-- "Get Notified When Jobs Open" (SRS 3.2.1). Removed when the subscriber cancels, or 48 hours without confirmation.
CREATE TABLE job_alerts (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    email VARCHAR(255) NOT NULL,
    keyword VARCHAR(200),
    department_id BIGINT,
    location VARCHAR(200),
    created_at TIMESTAMPTZ NOT NULL,
    confirmed_at TIMESTAMPTZ,
    -- Jobs published after this have not been announced yet
    checked_at TIMESTAMPTZ NOT NULL
);

CREATE INDEX idx_job_alerts_email ON job_alerts (email);
