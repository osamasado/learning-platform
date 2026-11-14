-- Teacher grading (Phase 5, issue #66): feedback per answer and per attempt, and who graded the attempt.
-- The grader is business history, so no cascade.
ALTER TABLE answers ADD COLUMN feedback TEXT;

ALTER TABLE assignment_attempts
    ADD COLUMN feedback   TEXT,
    ADD COLUMN grader_id  UUID REFERENCES users (id) ON DELETE RESTRICT;

CREATE INDEX idx_attempts_assignment_status ON assignment_attempts (assignment_id, status);
