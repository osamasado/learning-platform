package com.learningplatform.backend.notification;

import java.util.List;

/** One type and language as the settings page shows it: the text in force plus the built-in default. */
public record NotificationTemplateDto(
        String type,
        String label,
        String audience,
        String locale,
        String subject,
        String body,
        boolean custom,
        String defaultSubject,
        String defaultBody,
        List<NotificationTemplateDefinition.Placeholder> placeholders) {
}
