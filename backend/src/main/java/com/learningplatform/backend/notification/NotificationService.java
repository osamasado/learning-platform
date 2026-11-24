package com.learningplatform.backend.notification;

import java.time.Instant;
import java.util.Map;

import org.springframework.stereotype.Service;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class NotificationService {

    private static final String STAFF_RECIPIENT = "staff";

    private final NotificationRepository notificationRepository;
    private final NotificationTemplateService templateService;
    private final NotificationSettingsService settingsService;

    /**
     * Queues a staff notification built from the admin-editable template of {@code type}. Does nothing
     * when an admin switched this notification type off.
     */
    public void enqueueStaff(String type, String replyToEmail, Map<String, String> values) {
        if (!settingsService.isTypeEnabled(type)) {
            return;
        }
        NotificationTemplateService.Rendered text = templateService.render(type, "en", values);
        save(type, STAFF_RECIPIENT, replyToEmail, text.subject(), text.body(), null);
    }

    /**
     * Queues a notification for one recipient in the recipient's language, once per {@code dedupKey}.
     * Returns whether a new row was created; false for a repeat or when the type is switched off.
     */
    public boolean enqueueOnceFromTemplate(String type, String recipientEmail, String locale,
            Map<String, String> values, String dedupKey) {
        if (!settingsService.isTypeEnabled(type)) {
            return false;
        }
        NotificationTemplateService.Rendered text = templateService.render(type, locale, values);
        return enqueueOnce(type, recipientEmail, text.subject(), text.body(), dedupKey);
    }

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
