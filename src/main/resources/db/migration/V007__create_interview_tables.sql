-- Interview module: Interview Notes Excel templates (UC-04.6) and interviews of Round 2 / Round 3
-- (UC-02.11 - UC-02.15). Interviewers of Round 2 have no ATS account (BRULE-02).

CREATE TABLE interview_templates (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    template_name VARCHAR(255) NOT NULL,
    file_name VARCHAR(255) NOT NULL,
    storage_key VARCHAR(500) NOT NULL,
    size_bytes BIGINT NOT NULL,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,

    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by VARCHAR(255),
    updated_by VARCHAR(255),
    is_deleted BOOLEAN NOT NULL DEFAULT FALSE,
    deleted_at TIMESTAMPTZ
);

CREATE TABLE interviews (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    application_id BIGINT NOT NULL,
    job_id BIGINT NOT NULL,
    candidate_id BIGINT NOT NULL,
    interview_round VARCHAR(30) NOT NULL,
    status VARCHAR(30) NOT NULL,
    scheduled_at TIMESTAMPTZ NOT NULL,
    duration_minutes INTEGER NOT NULL,
    location VARCHAR(500),
    interviewer_name VARCHAR(255) NOT NULL,
    interviewer_email VARCHAR(255) NOT NULL,
    interviewer_user_id BIGINT,
    template_id BIGINT,

    -- Interview Notes (BRULE-03) or the hiring manager's decision
    notes_interviewer_name VARCHAR(255),
    interview_date DATE,
    result VARCHAR(10),
    score NUMERIC(4, 1),
    comments TEXT,
    notes_file_key VARCHAR(500),
    notes_file_name VARCHAR(255),
    notes_imported_at TIMESTAMPTZ,
    cancel_reason VARCHAR(500),

    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by VARCHAR(255),
    updated_by VARCHAR(255),
    is_deleted BOOLEAN NOT NULL DEFAULT FALSE,
    deleted_at TIMESTAMPTZ,

    CONSTRAINT fk_interviews_application FOREIGN KEY (application_id) REFERENCES applications (id),
    CONSTRAINT fk_interviews_job FOREIGN KEY (job_id) REFERENCES jobs (id),
    CONSTRAINT fk_interviews_candidate FOREIGN KEY (candidate_id) REFERENCES candidates (id),
    CONSTRAINT fk_interviews_interviewer_user FOREIGN KEY (interviewer_user_id) REFERENCES users (id),
    CONSTRAINT fk_interviews_template FOREIGN KEY (template_id) REFERENCES interview_templates (id)
);

CREATE INDEX idx_interviews_application ON interviews (application_id);
CREATE INDEX idx_interviews_job_round ON interviews (job_id, interview_round, status);
CREATE INDEX idx_interviews_scheduled_at ON interviews (scheduled_at);
