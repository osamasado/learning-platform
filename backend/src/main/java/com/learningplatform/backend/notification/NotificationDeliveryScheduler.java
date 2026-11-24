package com.learningplatform.backend.notification;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/** Thin timer around {@link NotificationDeliveryService}; disable with {@code app.notifications.enabled=false}. */
@Component
@RequiredArgsConstructor
@Slf4j
@ConditionalOnProperty(name = "app.notifications.enabled", havingValue = "true", matchIfMissing = true)
class NotificationDeliveryScheduler {

    private final NotificationDeliveryService deliveryService;

    @Scheduled(fixedDelayString = "${app.notifications.poll-interval-ms:30000}",
            initialDelayString = "${app.notifications.poll-interval-ms:30000}")
    void run() {
        try {
            int sent = deliveryService.deliverPending();
            if (sent > 0) {
                log.info("Delivered {} notification(s).", sent);
            }
        } catch (RuntimeException e) {
            // A failed run must not stop the schedule; the next run retries what is still pending.
            log.error("Notification delivery run failed", e);
        }
    }
}
