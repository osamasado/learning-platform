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
        save(type, STAFF_RECIPIENT, replyToEmail, subject, body, null);
    }

    /**
     * Enqueues a notification for a specific recipient (an email address) unless one with the same
     * {@code dedupKey} already exists. Returns whether a new row was created. The unique index on
     * {@code dedup_key} is the final guard; this check keeps the common repeat case from failing.
     *
     * <p>TODO(Phase 8): subject/body are English placeholders until localized email templates and
     * the delivery worker exist; rows stay {@code pending} until then.
     */
    public boolean enqueueOnce(String type, String recipientEmail, String subject, String body, String dedupKey) {
        if (notificationRepository.existsByDedupKey(dedupKey)) {
            return false;
        }
        save(type, recipientEmail, null, subject, body, dedupKey);
        return true;
    }

    private void save(String type, String recipient, String replyToEmail, String subject, String body,
            String dedupKey) {
        Notification notification = new Notification();
        notification.setType(type);
        notification.setRecipient(recipient);
        notification.setReplyToEmail(replyToEmail);
        notification.setSubject(subject);
        notification.setBody(body);
        notification.setStatus(NotificationStatus.PENDING);
        notification.setDedupKey(dedupKey);
        notification.setCreatedAt(Instant.now());
        notificationRepository.save(notification);
    }
}
