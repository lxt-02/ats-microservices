-- SRS entity 18: changes in every service and refused requests. Only added to, never changed.
CREATE TABLE audit_logs (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    entity_type VARCHAR(50) NOT NULL,
    entity_id BIGINT,
    action VARCHAR(20) NOT NULL,
    -- [{"field", "oldValue", "newValue"}] without personal data
    changes TEXT NOT NULL,
    -- NULL: the system or a visitor without an account
    user_id BIGINT,
    ip_address VARCHAR(45),
    occurred_at TIMESTAMPTZ NOT NULL
);

CREATE INDEX idx_audit_logs_occurred ON audit_logs (occurred_at);
CREATE INDEX idx_audit_logs_entity ON audit_logs (entity_type, entity_id);
CREATE INDEX idx_audit_logs_user ON audit_logs (user_id);
