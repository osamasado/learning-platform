CREATE TABLE trial_bookings (
    id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    course_id   UUID NOT NULL REFERENCES courses (id),
    full_name   VARCHAR(200) NOT NULL,
    email       VARCHAR(320) NOT NULL,
    message     TEXT,
    status      VARCHAR(20) NOT NULL DEFAULT 'new',
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT ck_trial_bookings_status CHECK (status IN ('new', 'contacted', 'converted', 'cancelled'))
);

CREATE INDEX idx_trial_bookings_status ON trial_bookings (status);

-- Generic outbound notification queue (CLAUDE.md "notifications" table). Phase 8 will add the
-- worker that actually sends these and marks them 'sent'/'failed'; for now, trial bookings and
-- contact messages just enqueue a 'pending' row here instead of only being logged.
CREATE TABLE notifications (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    type            VARCHAR(50)  NOT NULL,
    recipient       VARCHAR(200) NOT NULL,
    reply_to_email  VARCHAR(320),
    subject         VARCHAR(200) NOT NULL,
    body            TEXT NOT NULL,
    status          VARCHAR(20)  NOT NULL DEFAULT 'pending',
    created_at      TIMESTAMPTZ  NOT NULL DEFAULT now(),
    sent_at         TIMESTAMPTZ,
    CONSTRAINT ck_notifications_status CHECK (status IN ('pending', 'sent', 'failed'))
);

CREATE INDEX idx_notifications_status ON notifications (status);
