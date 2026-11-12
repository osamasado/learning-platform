-- File bytes live in object storage (CLAUDE.md database rules); only metadata is kept here.
CREATE TABLE media_assets (
    id                 UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    -- Business history must survive account changes, so no cascade.
    uploader_id        UUID NOT NULL REFERENCES users (id) ON DELETE RESTRICT,
    original_filename  VARCHAR(255) NOT NULL,
    content_type       VARCHAR(100) NOT NULL,
    size_bytes         BIGINT NOT NULL,
    -- Random key the storage backend files the bytes under; never derived from the client filename.
    storage_key        VARCHAR(100) NOT NULL,
    created_at         TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT uq_media_assets_storage_key UNIQUE (storage_key),
    CONSTRAINT ck_media_assets_size CHECK (size_bytes > 0)
);

CREATE INDEX idx_media_assets_uploader_id ON media_assets (uploader_id);

-- Lesson content may now point at an uploaded asset instead of an external URL. RESTRICT: an asset
-- that lesson content still uses cannot be deleted from under it.
ALTER TABLE lesson_contents
    ADD COLUMN media_asset_id UUID REFERENCES media_assets (id) ON DELETE RESTRICT;

CREATE INDEX idx_lesson_contents_media_asset_id ON lesson_contents (media_asset_id);

ALTER TABLE lesson_contents DROP CONSTRAINT ck_lesson_contents_payload;
ALTER TABLE lesson_contents ADD CONSTRAINT ck_lesson_contents_payload CHECK (
    (content_type = 'text' AND body_text IS NOT NULL AND media_asset_id IS NULL)
    OR (content_type = 'link' AND resource_url IS NOT NULL AND media_asset_id IS NULL)
    OR (content_type IN ('video', 'audio', 'document')
        AND (resource_url IS NOT NULL OR media_asset_id IS NOT NULL)));
