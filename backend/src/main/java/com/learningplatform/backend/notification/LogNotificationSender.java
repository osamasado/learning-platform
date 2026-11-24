package com.learningplatform.backend.notification;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import lombok.extern.slf4j.Slf4j;

/** Default sender for local development: logs the message and sends nothing. */
@Component
@ConditionalOnProperty(name = "app.notifications.sender", havingValue = "log", matchIfMissing = true)
@Slf4j
class LogNotificationSender implements NotificationSender {

    @Override
    public void send(String to, String replyTo, String subject, String body) {
        log.info("Notification (log sender, nothing is emailed) to={} replyTo={} subject=\"{}\"\n{}", to, replyTo,
                subject, body);
    }
}
