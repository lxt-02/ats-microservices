-- BRULE-21: one row per interviewer (lower case email), locked while an interview is planned so that two recruiters
-- cannot book the same interviewer at the same time.
CREATE TABLE interviewer_calendars (
    interviewer_email VARCHAR(255) PRIMARY KEY
);

CREATE INDEX idx_interviews_interviewer_scheduled_at ON interviews (interviewer_email, scheduled_at);
