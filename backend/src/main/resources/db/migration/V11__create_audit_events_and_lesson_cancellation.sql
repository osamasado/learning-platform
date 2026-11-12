-- Append-only record of sensitive changes (CLAUDE.md section 7: audit role changes, payments/refunds,
-- grades, enrollment changes, and lesson cancellations). Generic on purpose so later phases reuse it;
-- `detail` is plain text, not JSONB, per the "JSONB only for provider payloads" database rule.
CREATE TABLE audit_events (
    id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    -- Business history must survive account changes, so no cascade.
    actor_id    UUID NOT NULL REFERENCES users (id) ON DELETE RESTRICT,
    action      VARCHAR(64) NOT NULL,
    entity_type VARCHAR(64) NOT NULL,
    entity_id   UUID NOT NULL,
    detail      TEXT,
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX idx_audit_events_entity ON audit_events (entity_type, entity_id);
CREATE INDEX idx_audit_events_created_at ON audit_events (created_at);

ALTER TABLE lessons
    ADD COLUMN cancelled_at         TIMESTAMPTZ,
    ADD COLUMN cancellation_reason  VARCHAR(1000);

-- Notification deduplication (CLAUDE.md section 9): a notification with a dedup key is enqueued at
-- most once; rows without a key (trial bookings, contact messages) are unaffected.
ALTER TABLE notifications ADD COLUMN dedup_key VARCHAR(200);

CREATE UNIQUE INDEX uq_notifications_dedup_key ON notifications (dedup_key) WHERE dedup_key IS NOT NULL;
