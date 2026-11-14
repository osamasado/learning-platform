package com.learningplatform.backend.progress;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import com.learningplatform.backend.assignment.TeacherAttemptDto;

/**
 * The teacher's overview: for each assigned course the number of active students, lessons and the average
 * completion, plus the attempts waiting for grading (oldest first, capped).
 */
public record TeacherDashboardDto(
        long pendingGradingTotal,
        List<CourseEntry> courses,
        List<PendingSubmission> pendingSubmissions) {

    public record CourseEntry(
            UUID courseId,
            String slug,
            String title,
            int activeStudents,
            int lessons,
            int averageCompletionPercent,
            long pendingGrading) {
    }

    public record PendingSubmission(
            UUID attemptId,
            UUID assignmentId,
            String assignmentTitle,
            UUID courseId,
            int attemptNumber,
            TeacherAttemptDto.StudentRef student,
            Instant submittedAt) {
    }
}
