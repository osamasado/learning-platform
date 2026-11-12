-- Id of the meeting a MeetingProvider (for example Zoom) created for this lesson. Null when the
-- meeting link was entered manually or no provider is configured.
ALTER TABLE lessons ADD COLUMN meeting_external_id VARCHAR(100);
