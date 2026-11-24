-- Admin-editable notification settings (#103). Values here override the application properties,
-- which stay as the defaults until something is saved. The SMTP password is stored encrypted.
CREATE TABLE app_settings (
    setting_key    VARCHAR(100) PRIMARY KEY,
    setting_value  TEXT NOT NULL,
    updated_at     TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_by     UUID REFERENCES users (id) ON DELETE SET NULL
);

-- Overrides of the built-in email texts, one row per notification type and language.
CREATE TABLE notification_templates (
    type        VARCHAR(50) NOT NULL,
    locale      VARCHAR(5)  NOT NULL,
    subject     VARCHAR(200) NOT NULL,
    body        TEXT NOT NULL,
    updated_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_by  UUID REFERENCES users (id) ON DELETE SET NULL,
    PRIMARY KEY (type, locale),
    CONSTRAINT ck_notification_templates_locale CHECK (locale IN ('en', 'ar', 'de'))
);
