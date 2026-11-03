CREATE TABLE course_teachers (
    id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    course_id   UUID NOT NULL REFERENCES courses (id) ON DELETE CASCADE,
    teacher_id  UUID NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT uq_course_teachers_course_teacher UNIQUE (course_id, teacher_id)
);

-- Supports "which courses is this teacher assigned to" lookups, used by the
-- teacher-ownership checks CLAUDE.md §6 requires on Phase 4+ /teacher/** endpoints.
CREATE INDEX idx_course_teachers_teacher_id ON course_teachers (teacher_id);
