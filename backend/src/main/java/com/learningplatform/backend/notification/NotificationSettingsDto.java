package com.learningplatform.backend.notification;

import java.util.List;

/** What the settings page reads. The SMTP password is never included, only whether one is set. */
public record NotificationSettingsDto(
        String sender,
        boolean workerEnabled,
        int maxAttempts,
        String staffAddress,
        String fromAddress,
        String fromName,
        Smtp smtp,
        List<TypeSetting> types,
        boolean encryptionConfigured,
        String deliveryBlockedReason) {

    public record Smtp(String host, int port, String username, boolean passwordSet, boolean auth, boolean startTls) {
    }

    public record TypeSetting(String type, String label, String audience, boolean enabled) {
    }
}
