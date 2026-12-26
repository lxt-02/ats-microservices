-- Money spent on recruiting, entered by hand, for the cost per hire in the reports (non-UI function 18, BG3)
CREATE TABLE recruitment_costs (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    cost_date DATE NOT NULL,
    amount NUMERIC(15, 2) NOT NULL,
    -- As in the source report, e.g. LinkedIn; NULL: no single source
    source VARCHAR(150),
    -- NULL: for all jobs
    job_id BIGINT,
    description VARCHAR(500),

    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by VARCHAR(255),
    updated_by VARCHAR(255),

    CONSTRAINT ck_recruitment_costs_amount CHECK (amount > 0),
    CONSTRAINT fk_recruitment_costs_job FOREIGN KEY (job_id) REFERENCES jobs (id)
);

CREATE INDEX idx_recruitment_costs_date ON recruitment_costs (cost_date);
