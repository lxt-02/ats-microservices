-- SLA module: time limit per pipeline stage, working calendar, stage clocks and alerts (BRULE-25, UC-02.24, UC-04.8)

CREATE TABLE sla_stage_limits (
    stage VARCHAR(30) PRIMARY KEY,
    limit_hours INTEGER NOT NULL,
    enabled BOOLEAN NOT NULL,
    escalation_contact VARCHAR(30) NOT NULL,

    CONSTRAINT ck_sla_stage_limits_hours CHECK (limit_hours BETWEEN 1 AND 400)
);

INSERT INTO sla_stage_limits (stage, limit_hours, enabled, escalation_contact) VALUES
    ('NEW', 8, TRUE, 'HIRING_MANAGER'),
    ('CV_SCREENING', 24, TRUE, 'HIRING_MANAGER'),
    ('CV_PASSED', 24, TRUE, 'HIRING_MANAGER'),
    ('TECHNICAL_INTERVIEW', 16, TRUE, 'HIRING_MANAGER'),
    ('TECH_PASSED', 24, TRUE, 'HIRING_MANAGER'),
    ('HM_INTERVIEW', 16, TRUE, 'HR_DIRECTOR'),
    ('OFFERED', 40, TRUE, 'HIRING_MANAGER');

-- One row. Days are ISO numbers (1 = Monday), hours are in the business time zone (GMT+7).
CREATE TABLE sla_working_time (
    id INTEGER PRIMARY KEY,
    working_days VARCHAR(20) NOT NULL,
    working_hours VARCHAR(200) NOT NULL
);

INSERT INTO sla_working_time (id, working_days, working_hours) VALUES (1, '1,2,3,4,5', '08:30-12:00,13:00-17:30');

CREATE TABLE sla_holidays (
    holiday DATE PRIMARY KEY,
    holiday_name VARCHAR(150) NOT NULL
);

CREATE TABLE sla_settings_changes (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    old_value TEXT NOT NULL,
    new_value TEXT NOT NULL,
    changed_by VARCHAR(255) NOT NULL,
    changed_at TIMESTAMPTZ NOT NULL
);

-- One row per stage entry. The limit and the due time do not change when the settings change.
CREATE TABLE sla_clocks (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    application_id BIGINT NOT NULL,
    job_id BIGINT NOT NULL,
    stage VARCHAR(30) NOT NULL,
    limit_hours INTEGER NOT NULL,
    escalation_contact VARCHAR(30) NOT NULL,
    entered_at TIMESTAMPTZ NOT NULL,
    starts_at TIMESTAMPTZ NOT NULL,
    warn_at TIMESTAMPTZ NOT NULL,
    due_at TIMESTAMPTZ NOT NULL,
    escalate_at TIMESTAMPTZ NOT NULL,
    stopped_at TIMESTAMPTZ
);

CREATE INDEX idx_sla_clocks_application ON sla_clocks (application_id);
CREATE INDEX idx_sla_clocks_running ON sla_clocks (stopped_at, warn_at);

-- Every level once per stage entry. recipient_user_id is NULL for the HR director, who has no account.
CREATE TABLE sla_alerts (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    clock_id BIGINT NOT NULL,
    alert_level VARCHAR(20) NOT NULL,
    recipient_role VARCHAR(30) NOT NULL,
    recipient_user_id BIGINT,
    raised_at TIMESTAMPTZ NOT NULL,

    CONSTRAINT uq_sla_alerts_level UNIQUE (clock_id, alert_level),
    CONSTRAINT fk_sla_alerts_clock FOREIGN KEY (clock_id) REFERENCES sla_clocks (id)
);

CREATE INDEX idx_sla_alerts_recipient ON sla_alerts (recipient_user_id);
