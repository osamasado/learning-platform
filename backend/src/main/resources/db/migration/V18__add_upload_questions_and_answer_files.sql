-- File and audio submissions (Phase 5, issue #65). Two question types are answered by uploading a file;
-- the file is a private media asset (V12) referenced by the answer. RESTRICT: an asset that an answer
-- still uses cannot be deleted from under it.
ALTER TABLE questions DROP CONSTRAINT ck_questions_type;
ALTER TABLE questions ADD CONSTRAINT ck_questions_type CHECK (
    question_type IN ('single_choice', 'multiple_choice', 'true_false', 'short_text', 'file_upload', 'audio_upload'));

ALTER TABLE answers
    ADD COLUMN media_asset_id UUID REFERENCES media_assets (id) ON DELETE RESTRICT;

CREATE INDEX idx_answers_media_asset_id ON answers (media_asset_id);
