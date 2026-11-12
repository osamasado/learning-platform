package com.learningplatform.backend.lesson;

import java.time.Instant;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Optional;
import java.util.UUID;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.learningplatform.backend.course.CourseRepository;
import com.learningplatform.backend.enrollment.EnrollmentRepository;
import com.learningplatform.backend.enrollment.EnrollmentStatus;
import com.learningplatform.backend.security.User;

import lombok.RequiredArgsConstructor;

/**
 * Student-facing lesson access (CLAUDE.md §6: verify ownership and active enrollment; §9: locked
 * lessons must not be reachable through direct API calls).
 *
 * <p>Availability rules, evaluated server-side on every request:
 * <ul>
 *   <li>Drafts are invisible to students (404). Cancelled lessons are listed but always locked.</li>
 *   <li>{@code always}: open once published.</li>
 *   <li>{@code scheduled}: open once {@code startsAt} has passed; locked if it has no start time.</li>
 *   <li>{@code sequential}: the first visible lesson is open; every later one requires the previous
 *       visible lesson to be {@code completed}. This is the interim rule: Phase 5 replaces it with
 *       per-student lesson progress plus any required-to-unlock assignment (the
 *       {@link #previousLessonSatisfied} method is the single place to change).</li>
 * </ul>
 */
@Service
@RequiredArgsConstructor
public class StudentLessonService {

    static final String REASON_CANCELLED = "cancelled";
    static final String REASON_NOT_STARTED = "not_started";
    static final String REASON_NO_START_TIME = "no_start_time";
    static final String REASON_PREVIOUS_INCOMPLETE = "previous_lesson_incomplete";

    private final LessonRepository lessonRepository;
    private final LessonContentRepository lessonContentRepository;
    private final CourseRepository courseRepository;
    private final EnrollmentRepository enrollmentRepository;

    @Transactional(readOnly = true)
    public List<StudentLessonDto> listLessons(User student, UUID courseId) {
        if (!courseRepository.existsById(courseId)) {
            throw new NoSuchElementException("No course found with id '" + courseId + "'");
        }
        requireActiveEnrollment(student, courseId);

        List<Lesson> visible = visibleLessons(courseId);
        Instant now = Instant.now();
        return visible.stream().map(lesson -> toDto(lesson, lockReason(lesson, visible, now))).toList();
    }

    @Transactional(readOnly = true)
    public StudentLessonDetailDto getLesson(User student, UUID lessonId) {
        UUID courseId = lessonRepository.findCourseIdById(lessonId)
                .orElseThrow(() -> new NoSuchElementException("No lesson found with id '" + lessonId + "'"));
        requireActiveEnrollment(student, courseId);

        List<Lesson> visible = visibleLessons(courseId);
        Lesson lesson = visible.stream().filter(l -> l.getId().equals(lessonId)).findFirst()
                // A draft is indistinguishable from a lesson that does not exist.
                .orElseThrow(() -> new NoSuchElementException("No lesson found with id '" + lessonId + "'"));

        String reason = lockReason(lesson, visible, Instant.now());
        if (reason != null) {
            throw new LessonLockedException(reason);
        }

        List<LessonContentDto> contents = lessonContentRepository.findByLessonId(lessonId).stream()
                .map(c -> new LessonContentDto(c.getId(), lessonId, c.getContentType(), c.getTitle(),
                        c.getBodyText(), c.getResourceUrl(),
                        c.getMediaAsset() == null ? null : c.getMediaAsset().getId(), c.getSortOrder()))
                .toList();
        return new StudentLessonDetailDto(toDto(lesson, null), lesson.getMeetingUrl(), contents);
    }

    /**
     * True when the student may currently read a lesson that uses the asset: active enrollment, lesson
     * visible (not a draft), and unlocked by its availability rule right now. Same rules as
     * {@link #getLesson}, so a locked lesson cannot leak its files through the media endpoints.
     */
    @Transactional(readOnly = true)
    public boolean hasUnlockedLessonUsingAsset(User student, UUID assetId) {
        Instant now = Instant.now();
        for (Lesson lesson : lessonContentRepository.findLessonsUsingAsset(assetId)) {
            UUID courseId = lesson.getCourse().getId();
            if (!enrollmentRepository.existsByCourseIdAndStudentIdAndStatus(courseId, student.getId(),
                    EnrollmentStatus.ACTIVE)) {
                continue;
            }
            List<Lesson> visible = visibleLessons(courseId);
            boolean isVisible = visible.stream().anyMatch(l -> l.getId().equals(lesson.getId()));
            if (isVisible && lockReason(lesson, visible, now) == null) {
                return true;
            }
        }
        return false;
    }

    private void requireActiveEnrollment(User student, UUID courseId) {
        if (!enrollmentRepository.existsByCourseIdAndStudentIdAndStatus(courseId, student.getId(),
                EnrollmentStatus.ACTIVE)) {
            throw new AccessDeniedException("You do not have an active enrollment in this course.");
        }
    }

    /** Published, completed, and cancelled lessons in sequence order; drafts are excluded. */
    private List<Lesson> visibleLessons(UUID courseId) {
        return lessonRepository.findByCourseId(courseId).stream()
                .filter(l -> !LessonStatus.DRAFT.equals(l.getStatus()))
                .toList();
    }

    private String lockReason(Lesson lesson, List<Lesson> visible, Instant now) {
        if (LessonStatus.CANCELLED.equals(lesson.getStatus())) {
            return REASON_CANCELLED;
        }
        return switch (lesson.getAvailabilityMode()) {
            case "always" -> null;
            case "scheduled" -> {
                if (lesson.getStartsAt() == null) {
                    yield REASON_NO_START_TIME;
                }
                yield now.isBefore(lesson.getStartsAt()) ? REASON_NOT_STARTED : null;
            }
            // "sequential" and, defensively, anything unknown (the DB constrains the values).
            default -> previousLessonSatisfied(lesson, visible) ? null : REASON_PREVIOUS_INCOMPLETE;
        };
    }

    private boolean previousLessonSatisfied(Lesson lesson, List<Lesson> visible) {
        Optional<Lesson> previous = visible.stream()
                .filter(l -> !LessonStatus.CANCELLED.equals(l.getStatus()))
                .filter(l -> l.getSequenceNumber() < lesson.getSequenceNumber())
                .reduce((first, second) -> second); // list is ordered by sequence number
        return previous.isEmpty() || LessonStatus.COMPLETED.equals(previous.get().getStatus());
    }

    private StudentLessonDto toDto(Lesson lesson, String lockReason) {
        return new StudentLessonDto(lesson.getId(), lesson.getCourse().getId(), lesson.getTitle(),
                lesson.getDescription(), lesson.getSequenceNumber(), lesson.getStartsAt(), lesson.getEndsAt(),
                lesson.getStatus(), lesson.getAvailabilityMode(), lockReason != null, lockReason);
    }
}
