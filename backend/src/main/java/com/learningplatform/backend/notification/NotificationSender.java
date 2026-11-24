package com.learningplatform.backend.notification;

/** Delivers one message. Throw a {@link RuntimeException} when it could not be sent. */
public interface NotificationSender {

    void send(String to, String replyTo, String subject, String body);
}
