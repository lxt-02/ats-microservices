-- SCR-NOTE-001: a note is about the pre-screen or about an interview
ALTER TABLE evaluation_notes ADD COLUMN note_type VARCHAR(20) NOT NULL DEFAULT 'PRE_SCREEN';

-- The background job looks for CVs whose parsing was interrupted
CREATE INDEX idx_cvs_parse_status_updated_at ON cvs (parse_status, updated_at);
