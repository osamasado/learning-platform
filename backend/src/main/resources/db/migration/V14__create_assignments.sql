-- Assignment authoring (Phase 5, issue #61). Attempts and answers come in a later slice and will
-- reference assignments and questions with RESTRICT, so authored content with student work can never
-- be removed by a cascade.
CREATE TABLE assignments (
    id                  UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    -- Dependent of its lesson; only draft lessons can be deleted, and attempts (later) will block the cascade.
    lesson_id           UUID NOT NULL REFERENCES lessons (id) ON DELETE CASCADE,
    title               VARCHAR(255) NOT NULL,
    instructions        TEXT,
    due_at              TIMESTAMPTZ,
    -- The maximum score is not stored: it is the sum of the question points, so it cannot drift.
    max_attempts        INTEGER NOT NULL DEFAULT 1,
    attempt_scoring     VARCHAR(16) NOT NULL DEFAULT 'highest',
    required_to_unlock  BOOLEAN NOT NULL DEFAULT FALSE,
    status              VARCHAR(16) NOT NULL DEFAULT 'draft',
    version             BIGINT NOT NULL DEFAULT 0,
    created_at          TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at          TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT ck_assignments_max_attempts CHECK (max_attempts BETWEEN 1 AND 100),
    CONSTRAINT ck_assignments_attempt_scoring CHECK (attempt_scoring IN ('highest', 'latest')),
    CONSTRAINT ck_assignments_status CHECK (status IN ('draft', 'published'))
);

CREATE INDEX idx_assignments_lesson_id ON assignments (lesson_id);

CREATE TABLE questions (
    id               UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    assignment_id    UUID NOT NULL REFERENCES assignments (id) ON DELETE CASCADE,
    question_type    VARCHAR(32) NOT NULL,
    prompt           TEXT NOT NULL,
    points           NUMERIC(6,2) NOT NULL,
    sort_order       INTEGER NOT NULL DEFAULT 0,
    -- Accepted answers for short_text questions (answer key); NULL for choice questions.
    accepted_answers TEXT[],
    -- False when a teacher has to grade the answer by hand (for example a short_text without accepted answers).
    auto_graded      BOOLEAN NOT NULL DEFAULT TRUE,
    created_at       TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at       TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT ck_questions_type CHECK (question_type IN ('single_choice', 'multiple_choice', 'true_false', 'short_text')),
    CONSTRAINT ck_questions_points CHECK (points > 0)
);

CREATE INDEX idx_questions_assignment_id ON questions (assignment_id, sort_order);

CREATE TABLE question_options (
    id           UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    question_id  UUID NOT NULL REFERENCES questions (id) ON DELETE CASCADE,
    option_text  VARCHAR(1000) NOT NULL,
    sort_order   INTEGER NOT NULL DEFAULT 0,
    is_correct   BOOLEAN NOT NULL DEFAULT FALSE
);

CREATE INDEX idx_question_options_question_id ON question_options (question_id, sort_order);
