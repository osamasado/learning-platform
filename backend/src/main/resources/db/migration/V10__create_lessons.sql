CREATE TABLE lessons (
    id                   UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    course_id            UUID NOT NULL REFERENCES courses (id) ON DELETE RESTRICT,
    title                VARCHAR(255) NOT NULL,
    description          TEXT,
    sequence_number      INTEGER NOT NULL,
    starts_at            TIMESTAMPTZ,
    ends_at              TIMESTAMPTZ,
    meeting_url          VARCHAR(2048),
    status               VARCHAR(32) NOT NULL DEFAULT 'draft',
    availability_mode    VARCHAR(32) NOT NULL DEFAULT 'sequential',
    -- Set on a makeup lesson to point at the cancelled lesson it replaces (workflow itself is
    -- a later Phase 4 slice; the column lives here so the schema is stable).
    replaces_lesson_id   UUID REFERENCES lessons (id) ON DELETE RESTRICT,
    version              BIGINT NOT NULL DEFAULT 0,
    created_at           TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at           TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT ck_lessons_status CHECK (status IN ('draft', 'published', 'cancelled', 'completed')),
    CONSTRAINT ck_lessons_availability_mode CHECK (availability_mode IN ('sequential', 'scheduled', 'always')),
    CONSTRAINT ck_lessons_sequence_positive CHECK (sequence_number > 0),
    CONSTRAINT ck_lessons_schedule_order CHECK (ends_at IS NULL OR starts_at IS NULL OR ends_at > starts_at)
);

-- A cancelled lesson gives up its slot so a makeup lesson can reuse the same sequence number.
CREATE UNIQUE INDEX uq_lessons_course_sequence ON lessons (course_id, sequence_number)
    WHERE status <> 'cancelled';

CREATE INDEX idx_lessons_course_id ON lessons (course_id);
-- Supports calendar views and "today's lessons" lookups.
CREATE INDEX idx_lessons_starts_at ON lessons (starts_at);

CREATE TABLE lesson_contents (
    id            UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    -- Content has no historical value independent of its lesson, so it cascades.
    lesson_id     UUID NOT NULL REFERENCES lessons (id) ON DELETE CASCADE,
    content_type  VARCHAR(32) NOT NULL,
    title         VARCHAR(255) NOT NULL,
    body_text     TEXT,
    resource_url  VARCHAR(2048),
    sort_order    INTEGER NOT NULL DEFAULT 0,
    created_at    TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at    TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT ck_lesson_contents_type CHECK (content_type IN ('text', 'video', 'audio', 'document', 'link')),
    CONSTRAINT ck_lesson_contents_payload CHECK (
        (content_type = 'text' AND body_text IS NOT NULL)
        OR (content_type <> 'text' AND resource_url IS NOT NULL))
);

CREATE INDEX idx_lesson_contents_lesson_id ON lesson_contents (lesson_id, sort_order);
