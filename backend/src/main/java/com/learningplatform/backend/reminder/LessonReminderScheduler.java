package com.learningplatform.backend.reminder;

import java.time.Clock;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/** Thin timer around {@link LessonReminderService}; disable with {@code app.reminders.enabled=false}. */
@Component
@RequiredArgsConstructor
@Slf4j
@ConditionalOnProperty(name = "app.reminders.enabled", havingValue = "true", matchIfMissing = true)
class LessonReminderScheduler {

    private final LessonReminderService reminderService;
    private final Clock clock;

    @Scheduled(fixedDelayString = "${app.reminders.poll-interval-ms:60000}",
            initialDelayString = "${app.reminders.poll-interval-ms:60000}")
    void run() {
        try {
            int created = reminderService.sendDueReminders(clock.instant());
            if (created > 0) {
                log.info("Enqueued {} lesson reminder(s).", created);
            }
        } catch (RuntimeException e) {
            // A failed run must not stop the schedule; the next run retries everything still due.
            log.error("Lesson reminder run failed", e);
        }
    }
}
