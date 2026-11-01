CREATE TABLE courses (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    slug            VARCHAR(160) NOT NULL,
    status          VARCHAR(20)  NOT NULL DEFAULT 'draft',
    level           VARCHAR(40)  NOT NULL,
    language        VARCHAR(10)  NOT NULL,
    duration_weeks  INTEGER      NOT NULL,
    syllabus_highlights TEXT[]   NOT NULL DEFAULT '{}',
    created_at      TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at      TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT uq_courses_slug UNIQUE (slug),
    CONSTRAINT ck_courses_status CHECK (status IN ('draft', 'published')),
    CONSTRAINT ck_courses_duration_weeks CHECK (duration_weeks > 0)
);

CREATE INDEX idx_courses_status ON courses (status);

CREATE TABLE course_translations (
    id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    course_id   UUID NOT NULL REFERENCES courses (id) ON DELETE CASCADE,
    locale      VARCHAR(5) NOT NULL,
    title       VARCHAR(200) NOT NULL,
    description TEXT NOT NULL,
    CONSTRAINT uq_course_translations_course_locale UNIQUE (course_id, locale)
);
