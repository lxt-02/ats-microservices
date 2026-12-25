-- Matching module (SRS 3.9, UC-02.22, UC-02.23, BRULE-23, BRULE-24)

ALTER TABLE job_skills ADD COLUMN skill_level VARCHAR(20) NOT NULL DEFAULT 'REQUIRED';
ALTER TABLE jobs ADD COLUMN min_experience_years INTEGER;

-- Total work experience. experience_entered: typed by a recruiter, so parsing a CV does not change it
ALTER TABLE candidates ADD COLUMN experience_months INTEGER;
ALTER TABLE candidates ADD COLUMN experience_entered BOOLEAN NOT NULL DEFAULT FALSE;

-- Other names of a skill (ReactJS for React). name_key: lower case, one skill per name
CREATE TABLE skill_alternative_names (
    name_key VARCHAR(150) PRIMARY KEY,
    skill_id BIGINT NOT NULL,
    alternative_name VARCHAR(150) NOT NULL,

    CONSTRAINT fk_skill_alternative_names_skill FOREIGN KEY (skill_id) REFERENCES skills (id)
);

CREATE INDEX idx_skill_alternative_names_skill ON skill_alternative_names (skill_id);

-- One row per application; score is NULL until it has been calculated for the first time
CREATE TABLE match_scores (
    application_id BIGINT PRIMARY KEY,
    job_id BIGINT NOT NULL,
    candidate_id BIGINT NOT NULL,
    applied_at TIMESTAMPTZ NOT NULL,
    score INTEGER,
    required_matched INTEGER,
    breakdown TEXT,
    formula_version INTEGER,
    calculated_at TIMESTAMPTZ
);

CREATE INDEX idx_match_scores_job ON match_scores (job_id, score);
CREATE INDEX idx_match_scores_candidate ON match_scores (candidate_id);

-- What has to be calculated again: one application, or everything of a candidate or a job
CREATE TABLE match_score_requests (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    application_id BIGINT,
    candidate_id BIGINT,
    job_id BIGINT,
    created_at TIMESTAMPTZ NOT NULL
);

-- Past candidates who were invited to apply
CREATE TABLE job_invitations (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    job_id BIGINT NOT NULL,
    candidate_id BIGINT NOT NULL,
    invited_by VARCHAR(255) NOT NULL,
    invited_at TIMESTAMPTZ NOT NULL,

    CONSTRAINT uq_job_invitations_job_candidate UNIQUE (job_id, candidate_id)
);

CREATE INDEX idx_job_invitations_candidate ON job_invitations (candidate_id, invited_at);

-- Applications from before this migration get their score in the first background run
INSERT INTO match_scores (application_id, job_id, candidate_id, applied_at)
SELECT a.id, a.job_id, a.candidate_id, a.applied_at
  FROM applications a
  JOIN candidates c ON c.id = a.candidate_id
 WHERE a.is_deleted = FALSE AND c.is_deleted = FALSE;

INSERT INTO match_score_requests (job_id, created_at)
SELECT DISTINCT job_id, CURRENT_TIMESTAMP FROM match_scores;
