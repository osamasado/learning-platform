CREATE TABLE enrollments (
    id           UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    course_id    UUID NOT NULL REFERENCES courses (id) ON DELETE RESTRICT,
    student_id   UUID NOT NULL REFERENCES users (id) ON DELETE RESTRICT,
    status       VARCHAR(32) NOT NULL,
    enrolled_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    activated_at TIMESTAMPTZ,
    created_at   TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at   TIMESTAMPTZ NOT NULL DEFAULT now()
);

-- A student may only hold one non-cancelled enrollment per course at a time, but can re-enroll
-- after a cancellation.
CREATE UNIQUE INDEX uq_enrollments_active_course_student ON enrollments (course_id, student_id)
    WHERE status <> 'cancelled';

CREATE INDEX idx_enrollments_student_id ON enrollments (student_id);
CREATE INDEX idx_enrollments_course_id ON enrollments (course_id);
