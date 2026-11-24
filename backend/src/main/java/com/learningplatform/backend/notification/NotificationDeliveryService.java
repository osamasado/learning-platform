package com.learningplatform.backend.notification;

import java.time.Clock;
import java.util.List;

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
    private final Clock clock;
    private final String staffAddress;
    private final int batchSize;
    private final int maxAttempts;

    public NotificationDeliveryService(NotificationRepository notificationRepository, NotificationSender sender,
            Clock clock, @Value("${app.notifications.staff-address:}") String staffAddress,
            @Value("${app.notifications.batch-size:50}") int batchSize,
            @Value("${app.notifications.max-attempts:5}") int maxAttempts) {
        this.notificationRepository = notificationRepository;
        this.sender = sender;
        this.clock = clock;
        this.staffAddress = staffAddress;
        this.batchSize = batchSize;
        this.maxAttempts = maxAttempts;
    }

    /** Tries each pending notification (oldest first, up to the batch size) once; returns how many were sent. */
    public int deliverPending() {
        List<Notification> pending = notificationRepository.findByStatusOrderByCreatedAtAsc(
                NotificationStatus.PENDING, PageRequest.of(0, batchSize));
        int sent = 0;
        for (Notification notification : pending) {
            if (deliver(notification)) {
                sent++;
            }
        }
        return sent;
    }

    private boolean deliver(Notification notification) {
        notification.setAttempts(notification.getAttempts() + 1);
        boolean delivered = false;
        try {
            sender.send(resolveRecipient(notification), notification.getReplyToEmail(), notification.getSubject(),
                    notification.getBody());
            notification.setStatus(NotificationStatus.SENT);
            notification.setSentAt(clock.instant());
            notification.setLastError(null);
            delivered = true;
        } catch (RuntimeException e) {
            notification.setLastError(describe(e));
            if (notification.getAttempts() >= maxAttempts) {
                notification.setStatus(NotificationStatus.FAILED);
                log.error("Notification {} failed permanently after {} attempts", notification.getId(),
                        notification.getAttempts(), e);
            } else {
                log.warn("Notification {} failed (attempt {} of {}): {}", notification.getId(),
                        notification.getAttempts(), maxAttempts, notification.getLastError());
            }
        }
        notificationRepository.save(notification);
        return delivered;
    }

    private String resolveRecipient(Notification notification) {
        if ("staff".equals(notification.getRecipient()) && !staffAddress.isBlank()) {
            return staffAddress;
        }
        return notification.getRecipient();
    }

    private static String describe(RuntimeException e) {
        String text = e.getClass().getSimpleName() + (e.getMessage() == null ? "" : ": " + e.getMessage());
        return text.length() > 1000 ? text.substring(0, 1000) : text;
    }
}
