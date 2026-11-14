-- Strict lesson unlocking (Phase 5, issue #67): a required assignment counts as passed when the student's
-- result reaches this share of the maximum score. 50 is the default for new and existing assignments.
ALTER TABLE assignments
    ADD COLUMN pass_percentage INTEGER NOT NULL DEFAULT 50,
    ADD CONSTRAINT ck_assignments_pass_percentage CHECK (pass_percentage BETWEEN 0 AND 100);
