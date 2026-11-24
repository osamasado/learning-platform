package com.learningplatform.backend.notification;

/** The settings in force right now: saved values where an admin saved one, property defaults otherwise. */
public record NotificationSettings(
        String sender,
        boolean enabled,
        int maxAttempts,
        String staffAddress,
        String fromAddress,
        String fromName,
        String smtpHost,
        int smtpPort,
        String smtpUsername,
        boolean smtpPasswordSet,
        boolean smtpAuth,
        boolean smtpStartTls) {

    public static final String SENDER_LOG = "log";
    public static final String SENDER_SMTP = "smtp";
}
