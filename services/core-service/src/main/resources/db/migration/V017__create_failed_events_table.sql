-- UC-04.10: events a service could not process after all attempts (BRULE-30). One list for all services.
CREATE TABLE failed_events (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    event_id VARCHAR(36) NOT NULL,
    consumer VARCHAR(100) NOT NULL,
    event_type VARCHAR(100) NOT NULL,
    occurred_at TIMESTAMPTZ NOT NULL,
    message TEXT NOT NULL,
    attempts INTEGER NOT NULL,
    last_error VARCHAR(500),
    last_failed_at TIMESTAMPTZ NOT NULL,
    -- FAILED, REPLAYED (sent again; comes back as FAILED if it fails again) or DISMISSED
    status VARCHAR(20) NOT NULL,
    handled_by VARCHAR(255),
    handled_at TIMESTAMPTZ,
    dismiss_reason VARCHAR(500),

    CONSTRAINT uq_failed_events UNIQUE (event_id, consumer)
);

CREATE INDEX idx_failed_events_status ON failed_events (status, last_failed_at);
