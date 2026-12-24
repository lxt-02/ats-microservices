-- BRULE-18: hires are counted on the job, so "one more hire" is a single conditional UPDATE of one row.
-- version: optimistic locking, an update based on an outdated copy changes no row.

ALTER TABLE jobs ADD COLUMN hired_count INTEGER NOT NULL DEFAULT 0;
ALTER TABLE jobs ADD COLUMN version INTEGER NOT NULL DEFAULT 0;
ALTER TABLE applications ADD COLUMN version INTEGER NOT NULL DEFAULT 0;

-- No CHECK (hired_count <= positions_count): jobs from before this rule may already have too many hires
UPDATE jobs SET hired_count = (
    SELECT COUNT(*) FROM applications a
     WHERE a.job_id = jobs.id AND a.status = 'HIRED' AND a.is_deleted = FALSE
);
