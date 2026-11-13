-- Student attempts and answers (Phase 5, issue #63). Scores, correctness, and feedback are added by the
-- grading issues. Attempts are historical student data, so their parents use RESTRICT.
CREATE TABLE assignment_attempts (
    id                UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    assignment_id     UUID NOT NULL REFERENCES assignments (id) ON DELETE RESTRICT,
    enrollment_id     UUID NOT NULL REFERENCES enrollments (id) ON DELETE RESTRICT,
    attempt_number    INTEGER NOT NULL,
    -- 'graded' is used by the grading issues; it is allowed here so the constraint does not change later.
    status            VARCHAR(16) NOT NULL DEFAULT 'in_progress',
    started_at        TIMESTAMPTZ NOT NULL,
    submitted_at      TIMESTAMPTZ,
    duration_seconds  INTEGER,
    version           BIGINT NOT NULL DEFAULT 0,
    created_at        TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at        TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT uq_attempts_assignment_enrollment_number UNIQUE (assignment_id, enrollment_id, attempt_number),
    CONSTRAINT ck_attempts_status CHECK (status IN ('in_progress', 'submitted', 'graded')),
    CONSTRAINT ck_attempts_number_positive CHECK (attempt_number > 0),
    CONSTRAINT ck_attempts_submitted_at CHECK ((status = 'in_progress') = (submitted_at IS NULL))
);

-- A student can have only one unfinished attempt per assignment, even if two requests race.
CREATE UNIQUE INDEX uq_attempts_one_open ON assignment_attempts (assignment_id, enrollment_id)
    WHERE status = 'in_progress';

CREATE INDEX idx_attempts_enrollment_id ON assignment_attempts (enrollment_id);

CREATE TABLE answers (
    id             UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    -- An answer has no meaning without its attempt.
    attempt_id     UUID NOT NULL REFERENCES assignment_attempts (id) ON DELETE CASCADE,
    question_id    UUID NOT NULL REFERENCES questions (id) ON DELETE RESTRICT,
    text_response  TEXT,
    created_at     TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at     TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT uq_answers_attempt_question UNIQUE (attempt_id, question_id)
);

CREATE TABLE answer_selected_options (
    answer_id  UUID NOT NULL REFERENCES answers (id) ON DELETE CASCADE,
    option_id  UUID NOT NULL REFERENCES question_options (id) ON DELETE RESTRICT,
    PRIMARY KEY (answer_id, option_id)
);
