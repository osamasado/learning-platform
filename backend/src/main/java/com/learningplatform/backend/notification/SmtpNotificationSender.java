package com.learningplatform.backend.notification;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

/**
 * Sends plain-text email through Spring Mail ({@code spring.mail.*}). Active with
 * {@code app.notifications.sender=smtp}; startup fails if the sender address is missing or no mail
 * host is configured.
 *
 * <p>TODO: unverified against a real SMTP server, because no credentials are available in this
 * repository. Check delivery in a staging environment before relying on it.
 */
@Component
@ConditionalOnProperty(name = "app.notifications.sender", havingValue = "smtp")
class SmtpNotificationSender implements NotificationSender {

    private final JavaMailSender mailSender;
    private final String fromAddress;

    SmtpNotificationSender(JavaMailSender mailSender, @Value("${app.notifications.from-address:}") String fromAddress) {
        if (!StringUtils.hasText(fromAddress)) {
            throw new IllegalStateException("app.notifications.from-address must be set when the sender is smtp");
        }
        this.mailSender = mailSender;
        this.fromAddress = fromAddress;
    }

    @Override
    public void send(String to, String replyTo, String subject, String body) {
        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(fromAddress);
        message.setTo(to);
        if (StringUtils.hasText(replyTo)) {
            message.setReplyTo(replyTo);
        }
        message.setSubject(subject);
        message.setText(body);
        mailSender.send(message);
    }
}
