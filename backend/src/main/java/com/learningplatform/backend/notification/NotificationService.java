package com.learningplatform.backend.notification;

import java.time.Instant;

import org.springframework.stereotype.Service;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class NotificationService {

    private static final String STAFF_RECIPIENT = "staff";

    private final NotificationRepository notificationRepository;

    public void enqueue(String type, String replyToEmail, String subject, String body) {
        Notification notification = new Notification();
        notification.setType(type);
        notification.setRecipient(STAFF_RECIPIENT);
        notification.setReplyToEmail(replyToEmail);
        notification.setSubject(subject);
        notification.setBody(body);
        notification.setStatus(NotificationStatus.PENDING);
        notification.setCreatedAt(Instant.now());
        notificationRepository.save(notification);
    }
}
