-- Per-student lesson progress (Phase 5, issue #62). One row per enrollment and lesson, created when the
-- student first opens the lesson. A student with no row has not started it.
CREATE TABLE lesson_progress (
    id             UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    -- Progress is historical student data, so neither parent may be deleted from under it.
    enrollment_id  UUID NOT NULL REFERENCES enrollments (id) ON DELETE RESTRICT,
    lesson_id      UUID NOT NULL REFERENCES lessons (id) ON DELETE RESTRICT,
    status         VARCHAR(16) NOT NULL DEFAULT 'in_progress',
    opened_at      TIMESTAMPTZ NOT NULL,
    completed_at   TIMESTAMPTZ,
    created_at     TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at     TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT uq_lesson_progress_enrollment_lesson UNIQUE (enrollment_id, lesson_id),
    CONSTRAINT ck_lesson_progress_status CHECK (status IN ('in_progress', 'completed')),
    CONSTRAINT ck_lesson_progress_completed_at CHECK ((status = 'completed') = (completed_at IS NOT NULL))
);

-- Supports per-lesson progress reports for teachers and the dashboards.
CREATE INDEX idx_lesson_progress_lesson_id ON lesson_progress (lesson_id);
