package com.learningplatform.backend.lesson;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.learningplatform.backend.assignment.AssignmentResultService;
import com.learningplatform.backend.course.CourseRepository;
import com.learningplatform.backend.enrollment.Enrollment;
import com.learningplatform.backend.enrollment.EnrollmentRepository;
import com.learningplatform.backend.enrollment.EnrollmentStatus;
import com.learningplatform.backend.progress.LessonProgressDto;
import com.learningplatform.backend.progress.LessonProgressService;
import com.learningplatform.backend.progress.LessonProgressStatus;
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
 *   <li>{@code sequential}: the first visible lesson is open; every later one requires the student to
 *       have completed the previous visible lesson (per-student {@code lesson_progress}) <em>and</em> to
 *       have passed every published required-to-unlock assignment of that lesson (see
 *       {@link AssignmentResultService}). The {@link #sequentialLockReason} method is the single place
 *       for this rule.</li>
 * </ul>
 */
@Service
@RequiredArgsConstructor
public class StudentLessonService {

    static final String REASON_CANCELLED = "cancelled";
    static final String REASON_NOT_STARTED = "not_started";
    static final String REASON_NO_START_TIME = "no_start_time";
    static final String REASON_PREVIOUS_INCOMPLETE = "previous_lesson_incomplete";
    static final String REASON_ASSIGNMENT_NOT_PASSED = "required_assignment_not_passed";

    private final LessonRepository lessonRepository;
    private final LessonContentRepository lessonContentRepository;
    private final CourseRepository courseRepository;
    private final EnrollmentRepository enrollmentRepository;
    private final LessonProgressService progressService;
    private final AssignmentResultService assignmentResultService;

    @Transactional(readOnly = true)
    public List<StudentLessonDto> listLessons(User student, UUID courseId) {
        if (!courseRepository.existsById(courseId)) {
            throw new NoSuchElementException("No course found with id '" + courseId + "'");
        }
        Enrollment enrollment = requireActiveEnrollment(student, courseId);

        List<Lesson> visible = visibleLessons(courseId);
        Map<UUID, LessonProgressDto> progress = progressService.progressByLesson(enrollment.getId());
        Set<UUID> completed = completedIds(progress);
        Set<UUID> unpassed = assignmentResultService.lessonIdsWithUnpassedRequired(courseId, enrollment.getId());
        Instant now = Instant.now();
        return visible.stream()
                .map(lesson -> toDto(lesson, lockReason(lesson, visible, now, completed, unpassed),
                        progressStatus(progress, lesson.getId())))
                .toList();
    }

    /** Opening an unlocked lesson records "in progress" for the student, so this is not read-only. */
    @Transactional
    public StudentLessonDetailDto getLesson(User student, UUID lessonId) {
        OpenedLesson opened = requireUnlockedLesson(student, lessonId);
        Lesson lesson = opened.lesson();
        progressService.recordOpened(opened.enrollment(), lessonId);
        String progress = progressStatus(progressService.progressByLesson(opened.enrollment().getId()), lessonId);

        List<LessonContentDto> contents = lessonContentRepository.findByLessonId(lessonId).stream()
                .map(c -> new LessonContentDto(c.getId(), lessonId, c.getContentType(), c.getTitle(),
                        c.getBodyText(), c.getResourceUrl(),
                        c.getMediaAsset() == null ? null : c.getMediaAsset().getId(), c.getSortOrder()))
                .toList();
        return new StudentLessonDetailDto(toDto(lesson, null, progress), lesson.getMeetingUrl(), contents);
    }

    /**
     * Marks an unlocked lesson as completed for the student. The same checks as opening it apply, so a
     * locked, cancelled, or foreign lesson cannot be completed. Completing twice is harmless.
     */
    @Transactional
    public LessonProgressDto completeLesson(User student, UUID lessonId) {
        OpenedLesson opened = requireUnlockedLesson(student, lessonId);
        return progressService.complete(opened.enrollment(), lessonId);
    }

    private record OpenedLesson(Lesson lesson, Enrollment enrollment) {
    }

    /** Ownership, visibility, and availability checks shared by opening and completing a lesson. */
    private OpenedLesson requireUnlockedLesson(User student, UUID lessonId) {
        UUID courseId = lessonRepository.findCourseIdById(lessonId)
                .orElseThrow(() -> new NoSuchElementException("No lesson found with id '" + lessonId + "'"));
        Enrollment enrollment = requireActiveEnrollment(student, courseId);

        List<Lesson> visible = visibleLessons(courseId);
        Lesson lesson = visible.stream().filter(l -> l.getId().equals(lessonId)).findFirst()
                // A draft is indistinguishable from a lesson that does not exist.
                .orElseThrow(() -> new NoSuchElementException("No lesson found with id '" + lessonId + "'"));

        Set<UUID> completed = completedIds(progressService.progressByLesson(enrollment.getId()));
        Set<UUID> unpassed = assignmentResultService.lessonIdsWithUnpassedRequired(courseId, enrollment.getId());
        String reason = lockReason(lesson, visible, Instant.now(), completed, unpassed);
        if (reason != null) {
            throw new LessonLockedException(reason);
        }
        return new OpenedLesson(lesson, enrollment);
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
            Optional<Enrollment> enrollment = enrollmentRepository.findByCourseIdAndStudentIdAndStatus(courseId,
                    student.getId(), EnrollmentStatus.ACTIVE);
            if (enrollment.isEmpty()) {
                continue;
            }
            List<Lesson> visible = visibleLessons(courseId);
            Set<UUID> completed = completedIds(progressService.progressByLesson(enrollment.get().getId()));
            Set<UUID> unpassed = assignmentResultService.lessonIdsWithUnpassedRequired(courseId,
                    enrollment.get().getId());
            boolean isVisible = visible.stream().anyMatch(l -> l.getId().equals(lesson.getId()));
            if (isVisible && lockReason(lesson, visible, now, completed, unpassed) == null) {
                return true;
            }
        }
        return false;
    }

    /**
     * Verifies the student may currently use the lesson (active enrollment, not a draft, unlocked) and
     * returns that enrollment. Used by assignment endpoints so a locked lesson cannot be bypassed.
     */
    @Transactional(readOnly = true)
    public Enrollment requireUnlockedLessonEnrollment(User student, UUID lessonId) {
        return requireUnlockedLesson(student, lessonId).enrollment();
    }

    public Enrollment requireActiveEnrollment(User student, UUID courseId) {
        return enrollmentRepository.findByCourseIdAndStudentIdAndStatus(courseId, student.getId(),
                        EnrollmentStatus.ACTIVE)
                .orElseThrow(() -> new AccessDeniedException("You do not have an active enrollment in this course."));
    }

    private static Set<UUID> completedIds(Map<UUID, LessonProgressDto> progress) {
        return progress.values().stream()
                .filter(p -> LessonProgressStatus.COMPLETED.equals(p.status()))
                .map(LessonProgressDto::lessonId)
                .collect(Collectors.toSet());
    }

    private static String progressStatus(Map<UUID, LessonProgressDto> progress, UUID lessonId) {
        LessonProgressDto entry = progress.get(lessonId);
        return entry == null ? LessonProgressStatus.NOT_STARTED : entry.status();
    }

    /** Published, completed, and cancelled lessons in sequence order; drafts are excluded. */
    private List<Lesson> visibleLessons(UUID courseId) {
        return lessonRepository.findByCourseId(courseId).stream()
                .filter(l -> !LessonStatus.DRAFT.equals(l.getStatus()))
                .toList();
    }

    private String lockReason(Lesson lesson, List<Lesson> visible, Instant now, Set<UUID> completed,
            Set<UUID> unpassed) {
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
            default -> sequentialLockReason(lesson, visible, completed, unpassed);
        };
    }

    /**
     * Null when the previous visible, non-cancelled lesson is completed and none of its required
     * assignments is still unpassed (or there is no previous lesson).
     */
    private String sequentialLockReason(Lesson lesson, List<Lesson> visible, Set<UUID> completed,
            Set<UUID> unpassed) {
        Optional<Lesson> previous = visible.stream()
                .filter(l -> !LessonStatus.CANCELLED.equals(l.getStatus()))
                .filter(l -> l.getSequenceNumber() < lesson.getSequenceNumber())
                .reduce((first, second) -> second); // list is ordered by sequence number
        if (previous.isEmpty()) {
            return null;
        }
        if (!completed.contains(previous.get().getId())) {
            return REASON_PREVIOUS_INCOMPLETE;
        }
        return unpassed.contains(previous.get().getId()) ? REASON_ASSIGNMENT_NOT_PASSED : null;
    }

    private StudentLessonDto toDto(Lesson lesson, String lockReason, String progressStatus) {
        return new StudentLessonDto(lesson.getId(), lesson.getCourse().getId(), lesson.getTitle(),
                lesson.getDescription(), lesson.getSequenceNumber(), lesson.getStartsAt(), lesson.getEndsAt(),
                lesson.getStatus(), lesson.getAvailabilityMode(), lockReason != null, lockReason, progressStatus);
    }
}
