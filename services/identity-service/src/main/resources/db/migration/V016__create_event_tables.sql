-- Reliable event delivery (SRS 5.3.2, BRULE-30). An event is saved with the change it reports and sent to Kafka by the
-- relay; processed_events makes a repeated delivery harmless.

CREATE TABLE outbox_events (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    event_id VARCHAR(36) NOT NULL,
    event_type VARCHAR(100) NOT NULL,
    record_key VARCHAR(100) NOT NULL,
    message TEXT NOT NULL,
    created_at TIMESTAMPTZ NOT NULL,
    published_at TIMESTAMPTZ
);

CREATE INDEX idx_outbox_events_unpublished ON outbox_events (published_at, id);

-- One row: whoever locks it sends, so events leave in order
CREATE TABLE outbox_relay (
    id INTEGER PRIMARY KEY
);

INSERT INTO outbox_relay (id) VALUES (1);

CREATE TABLE processed_events (
    event_id VARCHAR(36) PRIMARY KEY,
    event_type VARCHAR(100) NOT NULL,
    message TEXT NOT NULL,
    processed_at TIMESTAMPTZ NOT NULL
);
