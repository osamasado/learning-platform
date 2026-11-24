package com.learningplatform.backend.notification;

import java.util.Arrays;

import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import com.learningplatform.backend.common.InvalidRequestException;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * The one {@link NotificationSender}: reads the settings on every send (#103), so an admin changing the
 * sender, server or addresses takes effect without a restart. {@code log} only logs the message;
 * {@code smtp} sends plain-text email.
 *
 * <p>TODO: unverified against a real SMTP server, because no credentials are available in this
 * repository. Check delivery in a staging environment before relying on it.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class ConfiguredNotificationSender implements NotificationSender {

    private final NotificationSettingsService settingsService;
    private final MailSenderFactory mailSenderFactory;

    @Override
    public void send(String to, String replyTo, String subject, String body) {
        NotificationSettings settings = settingsService.effective();
        if (NotificationSettings.SENDER_SMTP.equals(settings.sender())) {
            sendMail(settings, to, replyTo, subject, body);
        } else {
            log.info("Notification (log sender, nothing is emailed) to={} replyTo={} subject=\"{}\"\n{}", to,
                    replyTo, subject, body);
        }
    }

    /** Sends a test message with the saved SMTP settings, whatever the selected sender is. */
    public void sendTestEmail(String to) {
        NotificationSettings settings = settingsService.effective();
        if (settings.smtpHost().isBlank()) {
            throw new InvalidRequestException("The SMTP server host is not set.");
        }
        if (settings.fromAddress().isBlank()) {
            throw new InvalidRequestException("The sender (from) address is not set.");
        }
        sendMail(settings, to, null, "Test email from the learning platform",
                "This is a test message. If you can read it, the SMTP settings work.");
    }

    private void sendMail(NotificationSettings settings, String to, String replyTo, String subject, String body) {
        JavaMailSender mailSender = mailSenderFactory.create(settings, settingsService.smtpPassword());
        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(settings.fromName().isBlank() ? settings.fromAddress()
                : settings.fromName() + " <" + settings.fromAddress() + ">");
        message.setTo(Arrays.stream(to.split("[,;]")).map(String::trim).filter(StringUtils::hasText)
                .toArray(String[]::new));
        if (StringUtils.hasText(replyTo)) {
            message.setReplyTo(replyTo);
        }
        message.setSubject(subject);
        message.setText(body);
        mailSender.send(message);
    }
}
