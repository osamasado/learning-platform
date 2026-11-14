package com.learningplatform.backend.progress;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import com.learningplatform.backend.lesson.StudentLessonDto;

/**
 * A student's progress in one course. Cancelled lessons are listed but do not count towards the totals.
 * {@code assignments} covers published assignments of lessons that are currently unlocked; assignments of
 * locked lessons are not revealed. {@code status} is one of {@code not_started}, {@code in_progress},
 * {@code submitted} (waiting for a teacher) or {@code graded}.
 */
public record StudentCourseProgressDto(
        UUID courseId,
        String slug,
        String title,
        int totalLessons,
        int completedLessons,
        int percentComplete,
        StudentLessonDto nextLesson,
        List<StudentLessonDto> lessons,
        List<AssignmentProgress> assignments) {

    public record AssignmentProgress(
            UUID assignmentId,
            UUID lessonId,
            String title,
            Instant dueAt,
            boolean requiredToUnlock,
            int maxAttempts,
            long attemptsUsed,
            String status,
            BigDecimal score,
            BigDecimal maxScore,
            int passPercentage,
            boolean passed) {
    }
}
