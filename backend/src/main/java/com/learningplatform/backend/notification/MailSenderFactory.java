package com.learningplatform.backend.notification;

import java.util.Properties;

import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.JavaMailSenderImpl;
import org.springframework.stereotype.Component;

/** Builds a mail connection from the settings in force, so admin changes apply without a restart. */
@Component
public class MailSenderFactory {

    private static final String TIMEOUT_MS = "10000";

    public JavaMailSender create(NotificationSettings settings, String password) {
        JavaMailSenderImpl sender = new JavaMailSenderImpl();
        sender.setHost(settings.smtpHost());
        sender.setPort(settings.smtpPort());
        if (settings.smtpAuth()) {
            sender.setUsername(settings.smtpUsername());
            sender.setPassword(password);
        }
        Properties properties = sender.getJavaMailProperties();
        properties.put("mail.smtp.auth", String.valueOf(settings.smtpAuth()));
        properties.put("mail.smtp.starttls.enable", String.valueOf(settings.smtpStartTls()));
        // Without timeouts a dead mail server would block the delivery worker indefinitely.
        properties.put("mail.smtp.connectiontimeout", TIMEOUT_MS);
        properties.put("mail.smtp.timeout", TIMEOUT_MS);
        properties.put("mail.smtp.writetimeout", TIMEOUT_MS);
        return sender;
    }
}
