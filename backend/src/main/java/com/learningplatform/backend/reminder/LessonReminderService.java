package com.learningplatform.backend.reminder;

import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import com.learningplatform.backend.course.CourseTeacher;
import com.learningplatform.backend.course.CourseTeacherRepository;
import com.learningplatform.backend.enrollment.Enrollment;
import com.learningplatform.backend.enrollment.EnrollmentRepository;
import com.learningplatform.backend.enrollment.EnrollmentStatus;
import com.learningplatform.backend.lesson.Lesson;
import com.learningplatform.backend.lesson.LessonRepository;
import com.learningplatform.backend.lesson.LessonStatus;
import com.learningplatform.backend.notification.NotificationService;
import com.learningplatform.backend.notification.NotificationType;

import lombok.extern.slf4j.Slf4j;

/**
 * Enqueues "lesson starts soon" reminders for a course's assigned teachers and actively enrolled
 * students (#53).
 *
 * <ul>
 *   <li>A lesson is due when it is published and starts within the lead time (default 24 h) but has not
 *       started yet. Cancelled and draft lessons are never reminded. Windows are compared as instants, so
 *       time zones and DST cannot shift them.</li>
 *   <li>The dedup key contains lesson id, start instant, and recipient: one reminder per recipient per
 *       scheduled time, safe across restarts and several instances (the unique index is the final guard).
 *       A lesson moved to a new time gets a fresh reminder; a cancelled lesson's makeup is a new lesson
 *       and is reminded on its own.</li>
 *   <li>Each lesson is processed in its own transaction, so one failure does not block the others.</li>
 * </ul>
 *
 * <p>TODO(Phase 8): text is an English placeholder until localized templates and the delivery worker
 * exist; the five-minute Zoom reminders are also Phase 8.
 */
@Service
@Slf4j
public class LessonReminderService {

    private final LessonRepository lessonRepository;
    private final EnrollmentRepository enrollmentRepository;
    private final CourseTeacherRepository courseTeacherRepository;
    private final NotificationService notificationService;
    private final TransactionTemplate transactionTemplate;
    private final Duration leadTime;

    public LessonReminderService(LessonRepository lessonRepository, EnrollmentRepository enrollmentRepository,
            CourseTeacherRepository courseTeacherRepository, NotificationService notificationService,
            PlatformTransactionManager transactionManager,
            @Value("${app.reminders.lead-time-minutes:1440}") long leadTimeMinutes) {
        this.lessonRepository = lessonRepository;
        this.enrollmentRepository = enrollmentRepository;
        this.courseTeacherRepository = courseTeacherRepository;
        this.notificationService = notificationService;
        this.transactionTemplate = new TransactionTemplate(transactionManager);
        this.leadTime = Duration.ofMinutes(leadTimeMinutes);
    }

    /** Returns the number of notifications created by this run. */
    public int sendDueReminders(Instant now) {
        List<Lesson> due = transactionTemplate.execute(status ->
                lessonRepository.findPublishedStartingBetween(now, now.plus(leadTime)));
        int created = 0;
        for (Lesson lesson : due == null ? List.<Lesson>of() : due) {
            UUID lessonId = lesson.getId();
            try {
                Integer count = transactionTemplate.execute(status -> remind(lessonId, now));
                created += count == null ? 0 : count;
            } catch (RuntimeException e) {
                log.error("Could not enqueue reminders for lesson {}", lessonId, e);
            }
        }
        return created;
    }

    private int remind(UUID lessonId, Instant now) {
        // Re-read inside the transaction: the lesson may have been cancelled or moved since the scan.
        Lesson lesson = lessonRepository.findById(lessonId).orElse(null);
        if (lesson == null || !LessonStatus.PUBLISHED.equals(lesson.getStatus()) || lesson.getStartsAt() == null
                || !lesson.getStartsAt().isAfter(now) || lesson.getStartsAt().isAfter(now.plus(leadTime))) {
            return 0;
        }
        Map<String, String> recipients = new LinkedHashMap<>();
        for (CourseTeacher assignment : courseTeacherRepository.findByCourseId(lesson.getCourse().getId())) {
            recipients.put(assignment.getTeacher().getEmail(), assignment.getTeacher().getLocale());
        }
        for (Enrollment enrollment : enrollmentRepository.findByCourseIdWithDetails(lesson.getCourse().getId())) {
            if (EnrollmentStatus.ACTIVE.equals(enrollment.getStatus())) {
                recipients.put(enrollment.getStudent().getEmail(), enrollment.getStudent().getLocale());
            }
        }
        Map<String, String> values = Map.of(
                "lessonTitle", lesson.getTitle(),
                "courseSlug", lesson.getCourse().getSlug(),
                "startsAt", String.valueOf(lesson.getStartsAt()),
                "joinLine", lesson.getMeetingUrl() == null ? "" : " Join: " + lesson.getMeetingUrl());
        String keyPrefix = "reminder:" + lesson.getId() + ":" + lesson.getStartsAt().getEpochSecond() + ":";
        int created = 0;
        for (Map.Entry<String, String> recipient : recipients.entrySet()) {
            String email = recipient.getKey();
            if (notificationService.enqueueOnceFromTemplate(NotificationType.LESSON_REMINDER, email,
                    recipient.getValue(), values, keyPrefix + email)) {
                created++;
            }
        }
        return created;
    }
}
