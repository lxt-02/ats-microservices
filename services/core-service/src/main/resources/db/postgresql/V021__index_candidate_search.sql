-- NFR-PERF-06: keyword search over 100,000 candidates in under one second.
-- Trigram indexes serve LIKE '%keyword%'. PostgreSQL only, so this file is outside db/migration.
CREATE EXTENSION IF NOT EXISTS pg_trgm;

CREATE INDEX idx_candidates_full_name_trgm ON candidates USING GIN (LOWER(full_name) gin_trgm_ops);
CREATE INDEX idx_candidates_email_trgm ON candidates USING GIN (LOWER(email) gin_trgm_ops);
CREATE INDEX idx_candidates_phone_trgm ON candidates USING GIN (phone gin_trgm_ops);
CREATE INDEX idx_cvs_content_text_trgm ON cvs USING GIN (LOWER(content_text) gin_trgm_ops);
