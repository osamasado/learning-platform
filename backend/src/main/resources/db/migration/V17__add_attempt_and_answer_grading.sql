-- Auto-grading results (Phase 5, issue #64). Manual grading (#66) writes to the same columns.
-- An answer that has not been graded has NULL is_correct and score.
ALTER TABLE answers
    ADD COLUMN is_correct BOOLEAN,
    ADD COLUMN score NUMERIC(6,2),
    ADD CONSTRAINT ck_answers_score_non_negative CHECK (score IS NULL OR score >= 0);

-- score is the total of the graded answers so far. status = 'graded' means every answer is graded and
-- the score is final; a submitted attempt with answers waiting for a teacher stays 'submitted'.
ALTER TABLE assignment_attempts
    ADD COLUMN score NUMERIC(8,2),
    ADD COLUMN graded_at TIMESTAMPTZ,
    ADD CONSTRAINT ck_attempts_score_non_negative CHECK (score IS NULL OR score >= 0),
    ADD CONSTRAINT ck_attempts_graded CHECK ((status = 'graded') = (graded_at IS NOT NULL));
