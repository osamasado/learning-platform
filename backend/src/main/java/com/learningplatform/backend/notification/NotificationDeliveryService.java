package com.learningplatform.backend.notification;

import java.time.Clock;
import java.util.List;
import java.util.Optional;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;

import lombok.extern.slf4j.Slf4j;

/**
 * Sends 'pending' notifications (#101). Each row is saved on its own right after its delivery
 * attempt, so one failing message neither blocks nor rolls back the others, and no database
 * transaction is held open while the mail server is being contacted.
 *
 * <p>Known limits: one application instance is assumed (two workers could pick the same row), and a
 * crash between sending and saving would send that message again on the next run.
 */
@Service
@Slf4j
public class NotificationDeliveryService {

    private final NotificationRepository notificationRepository;
    private final NotificationSender sender;
    private final NotificationSettingsService settingsService;
    private final Clock clock;
    private final int batchSize;

    public NotificationDeliveryService(NotificationRepository notificationRepository, NotificationSender sender,
            NotificationSettingsService settingsService, Clock clock,
            @Value("${app.notifications.batch-size:50}") int batchSize) {
        this.notificationRepository = notificationRepository;
        this.sender = sender;
        this.settingsService = settingsService;
        this.clock = clock;
        this.batchSize = batchSize;
    }

    /** Tries each pending notification (oldest first, up to the batch size) once; returns how many were sent. */
    public int deliverPending() {
        // Settings are read on every run, so changes made on the admin settings page apply at once.
        NotificationSettings settings = settingsService.effective();
        if (!settings.enabled()) {
            return 0;
        }
        Optional<String> blocked = settingsService.deliveryBlockedReason();
        if (blocked.isPresent()) {
            // Not an attempt: rows stay pending (and are not counted as failures) until it is fixed.
            log.warn("Notification delivery is waiting for configuration: {}", blocked.get());
            return 0;
        }
        List<Notification> pending = notificationRepository.findByStatusOrderByCreatedAtAsc(
                NotificationStatus.PENDING, PageRequest.of(0, batchSize));
        int sent = 0;
        for (Notification notification : pending) {
            if (deliver(notification, settings)) {
                sent++;
            }
        }
        return sent;
    }

    private boolean deliver(Notification notification, NotificationSettings settings) {
        notification.setAttempts(notification.getAttempts() + 1);
        boolean delivered = false;
        try {
            sender.send(resolveRecipient(notification, settings), notification.getReplyToEmail(), notification.getSubject(),
                    notification.getBody());
            notification.setStatus(NotificationStatus.SENT);
            notification.setSentAt(clock.instant());
            notification.setLastError(null);
            delivered = true;
        } catch (RuntimeException e) {
            notification.setLastError(describe(e));
            if (notification.getAttempts() >= settings.maxAttempts()) {
                notification.setStatus(NotificationStatus.FAILED);
                log.error("Notification {} failed permanently after {} attempts", notification.getId(),
                        notification.getAttempts(), e);
            } else {
                log.warn("Notification {} failed (attempt {} of {}): {}", notification.getId(),
                        notification.getAttempts(), settings.maxAttempts(), notification.getLastError());
            }
        }
        notificationRepository.save(notification);
        return delivered;
    }

    private String resolveRecipient(Notification notification, NotificationSettings settings) {
        if ("staff".equals(notification.getRecipient()) && !settings.staffAddress().isBlank()) {
            return settings.staffAddress();
        }
        return notification.getRecipient();
    }

    private static String describe(RuntimeException e) {
        String text = e.getClass().getSimpleName() + (e.getMessage() == null ? "" : ": " + e.getMessage());
        return text.length() > 1000 ? text.substring(0, 1000) : text;
    }
}
