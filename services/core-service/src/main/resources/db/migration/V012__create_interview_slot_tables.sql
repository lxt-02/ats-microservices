-- Interview self-scheduling (UC-01.13, UC-02.21). As everywhere: no foreign keys to tables of other modules.

-- A published time of one interviewer. OPEN slots and scheduled interviews never overlap (BRULE-21, see
-- interviewer_calendars); the time of a BOOKED slot belongs to its interview.
CREATE TABLE interview_slots (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    job_id BIGINT NOT NULL,
    interview_round VARCHAR(30) NOT NULL,
    interviewer_name VARCHAR(255) NOT NULL,
    interviewer_email VARCHAR(255) NOT NULL,
    interviewer_user_id BIGINT,
    template_id BIGINT,
    starts_at TIMESTAMPTZ NOT NULL,
    ends_at TIMESTAMPTZ NOT NULL,
    location VARCHAR(500) NOT NULL,
    status VARCHAR(20) NOT NULL,
    interview_id BIGINT,

    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by VARCHAR(255),
    updated_by VARCHAR(255),

    CONSTRAINT fk_interview_slots_template FOREIGN KEY (template_id) REFERENCES interview_templates (id),
    CONSTRAINT fk_interview_slots_interview FOREIGN KEY (interview_id) REFERENCES interviews (id)
);

CREATE INDEX idx_interview_slots_job ON interview_slots (job_id, interview_round, status, starts_at);
CREATE INDEX idx_interview_slots_interviewer ON interview_slots (interviewer_email, status, starts_at);
CREATE INDEX idx_interview_slots_interview ON interview_slots (interview_id);

-- BRULE-22: permission of one application to book one round, and to move that interview once
CREATE TABLE booking_invitations (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    application_id BIGINT NOT NULL,
    job_id BIGINT NOT NULL,
    interview_round VARCHAR(30) NOT NULL,
    expires_at TIMESTAMPTZ NOT NULL,
    interview_id BIGINT,
    reschedule_used BOOLEAN NOT NULL DEFAULT FALSE,
    revoked BOOLEAN NOT NULL DEFAULT FALSE,
    unsuitable_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL,
    created_by VARCHAR(255),

    CONSTRAINT fk_booking_invitations_interview FOREIGN KEY (interview_id) REFERENCES interviews (id)
);

CREATE INDEX idx_booking_invitations_job ON booking_invitations (job_id, interview_round);
CREATE INDEX idx_booking_invitations_application ON booking_invitations (application_id, interview_round);

-- BRULE-20: only the hash of a link token is stored
CREATE TABLE booking_links (
    token_hash VARCHAR(64) PRIMARY KEY,
    invitation_id BIGINT NOT NULL,
    created_at TIMESTAMPTZ NOT NULL,

    CONSTRAINT fk_booking_links_invitation FOREIGN KEY (invitation_id) REFERENCES booking_invitations (id)
);

-- Reminders 24 and 2 hours before the start: when the current time was chosen, and which reminder is done
-- (0 none, 1 = 24 hours, 2 = 2 hours)
ALTER TABLE interviews ADD COLUMN planned_at TIMESTAMPTZ;
UPDATE interviews SET planned_at = updated_at;
ALTER TABLE interviews ALTER COLUMN planned_at SET NOT NULL;
ALTER TABLE interviews ADD COLUMN reminder_stage INTEGER NOT NULL DEFAULT 0;
