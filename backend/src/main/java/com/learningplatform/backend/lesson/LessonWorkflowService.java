package com.learningplatform.backend.lesson;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.UUID;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.learningplatform.backend.audit.AuditService;
import com.learningplatform.backend.common.InvalidRequestException;
import com.learningplatform.backend.enrollment.Enrollment;
import com.learningplatform.backend.enrollment.EnrollmentRepository;
import com.learningplatform.backend.enrollment.EnrollmentStatus;
import com.learningplatform.backend.meeting.LessonMeetingEvent;
import com.learningplatform.backend.notification.NotificationService;
import com.learningplatform.backend.notification.NotificationType;
import com.learningplatform.backend.security.User;

import lombok.RequiredArgsConstructor;

/**
 * Lesson cancellation and makeup scheduling (#50). Callers enforce role and teacher-course
 * assignment. Every state change writes an audit row and enqueues deduplicated notifications for the
 * course's actively enrolled students inside the same transaction.
 *
 * <p>A cancelled lesson gives up its sequence number (partial unique index), so the makeup reuses
 * it and sequential unlocking keeps working without gaps.
 */
@Service
@RequiredArgsConstructor
public class LessonWorkflowService {

    static final String ENTITY_TYPE = "lesson";
    static final String ACTION_CANCELLED = "lesson.cancelled";
    static final String ACTION_MAKEUP_SCHEDULED = "lesson.makeup_scheduled";

    private final LessonRepository lessonRepository;
    private final LessonContentRepository lessonContentRepository;
    private final EnrollmentRepository enrollmentRepository;
    private final AuditService auditService;
    private final NotificationService notificationService;
    private final LessonService lessonService;
    private final ApplicationEventPublisher eventPublisher;

    @Transactional
    public LessonDto cancelLesson(User actor, UUID lessonId, CancelLessonRequest request) {
        Lesson lesson = requireLesson(lessonId);
        switch (lesson.getStatus()) {
            case LessonStatus.PUBLISHED -> {
                // allowed
            }
            case LessonStatus.DRAFT -> throw new InvalidRequestException(
                    "A draft lesson was never visible to students; delete it instead of cancelling.");
            case LessonStatus.CANCELLED -> throw new InvalidRequestException("This lesson is already cancelled.");
            default -> throw new InvalidRequestException(
                    "A " + lesson.getStatus() + " lesson cannot be cancelled.");
        }

        Instant now = Instant.now();
        String reason = request.reason().strip();
        lesson.setStatus(LessonStatus.CANCELLED);
        lesson.setCancelledAt(now);
        lesson.setCancellationReason(reason);
        lesson.setUpdatedAt(now);
        lessonRepository.saveAndFlush(lesson);
        eventPublisher.publishEvent(new LessonMeetingEvent(lessonId, LessonMeetingEvent.Action.CANCEL));

        auditService.record(actor.getId(), ACTION_CANCELLED, ENTITY_TYPE, lessonId,
                "Cancelled lesson " + lesson.getSequenceNumber() + " '" + lesson.getTitle() + "' of course "
                        + lesson.getCourse().getSlug() + ". Reason: " + reason);

        notifyStudents(lesson, NotificationType.LESSON_CANCELLED, "cancelled:" + lessonId, Map.of(
                "lessonTitle", lesson.getTitle(),
                "courseSlug", lesson.getCourse().getSlug(),
                "reason", reason));

        return lessonService.getLesson(lessonId);
    }

    @Transactional
    public LessonDto scheduleMakeup(User actor, UUID cancelledLessonId, MakeupLessonRequest request) {
        Lesson original = requireLesson(cancelledLessonId);
        if (!LessonStatus.CANCELLED.equals(original.getStatus())) {
            throw new InvalidRequestException("Only a cancelled lesson can have a makeup lesson.");
        }
        if (lessonRepository.existsByReplacesLessonIdAndStatusNot(cancelledLessonId, LessonStatus.CANCELLED)) {
            throw new InvalidRequestException("This lesson already has a makeup lesson.");
        }
        if (!request.endsAt().isAfter(request.startsAt())) {
            throw new InvalidRequestException("endsAt must be after startsAt.");
        }
        Instant now = Instant.now();
        if (!request.startsAt().isAfter(now)) {
            throw new InvalidRequestException("A makeup lesson must start in the future.");
        }

        Lesson makeup = new Lesson();
        makeup.setCourse(original.getCourse());
        makeup.setTitle(request.title() == null ? "Makeup: " + original.getTitle() : request.title().strip());
        makeup.setDescription(original.getDescription());
        makeup.setSequenceNumber(original.getSequenceNumber());
        makeup.setStartsAt(request.startsAt());
        makeup.setEndsAt(request.endsAt());
        // A provider-created link belongs to the cancelled meeting and is dead: leave it empty so the
        // meeting provider creates a fresh one. A manually entered link is carried over.
        String inheritedUrl = original.getMeetingExternalId() != null ? null : original.getMeetingUrl();
        makeup.setMeetingUrl(request.meetingUrl() == null ? inheritedUrl : request.meetingUrl());
        makeup.setStatus(LessonStatus.PUBLISHED);
        makeup.setAvailabilityMode(original.getAvailabilityMode());
        makeup.setReplacesLesson(original);
        makeup.setCreatedAt(now);
        makeup.setUpdatedAt(now);
        makeup = lessonRepository.saveAndFlush(makeup);
        eventPublisher.publishEvent(new LessonMeetingEvent(makeup.getId(), LessonMeetingEvent.Action.SYNC));

        for (LessonContent source : lessonContentRepository.findByLessonId(cancelledLessonId)) {
            LessonContent copy = new LessonContent();
            copy.setLesson(makeup);
            copy.setContentType(source.getContentType());
            copy.setTitle(source.getTitle());
            copy.setBodyText(source.getBodyText());
            copy.setResourceUrl(source.getResourceUrl());
            copy.setMediaAsset(source.getMediaAsset());
            copy.setSortOrder(source.getSortOrder());
            copy.setCreatedAt(now);
            copy.setUpdatedAt(now);
            lessonContentRepository.save(copy);
        }

        auditService.record(actor.getId(), ACTION_MAKEUP_SCHEDULED, ENTITY_TYPE, makeup.getId(),
                "Scheduled makeup for cancelled lesson " + cancelledLessonId + " starting at "
                        + request.startsAt() + ".");

        notifyStudents(makeup, NotificationType.LESSON_MAKEUP_SCHEDULED, "makeup:" + makeup.getId(), Map.of(
                "lessonTitle", makeup.getTitle(),
                "originalLessonTitle", original.getTitle(),
                "courseSlug", original.getCourse().getSlug(),
                "startsAt", String.valueOf(request.startsAt())));

        return lessonService.getLesson(makeup.getId());
    }

    /** One notification per actively enrolled student; the dedup key makes repeats a no-op. */
    private void notifyStudents(Lesson lesson, String type, String keyPrefix, Map<String, String> values) {
        List<Enrollment> enrollments = enrollmentRepository.findByCourseIdWithDetails(lesson.getCourse().getId());
        for (Enrollment enrollment : enrollments) {
            if (EnrollmentStatus.ACTIVE.equals(enrollment.getStatus())) {
                String email = enrollment.getStudent().getEmail();
                notificationService.enqueueOnceFromTemplate(type, email, enrollment.getStudent().getLocale(), values,
                        keyPrefix + ":" + email);
            }
        }
    }

    private Lesson requireLesson(UUID lessonId) {
        return lessonRepository.findById(lessonId)
                .orElseThrow(() -> new NoSuchElementException("No lesson found with id '" + lessonId + "'"));
    }
}
