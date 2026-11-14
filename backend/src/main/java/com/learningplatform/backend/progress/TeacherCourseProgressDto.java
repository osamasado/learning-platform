package com.learningplatform.backend.progress;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** Per-student progress of one course, for the assigned teacher. */
public record TeacherCourseProgressDto(
        UUID courseId,
        String slug,
        String title,
        int totalLessons,
        int requiredAssignments,
        List<StudentEntry> students) {

    public record StudentEntry(
            UUID studentId,
            String fullName,
            String email,
            int completedLessons,
            int percentComplete,
            int requiredAssignmentsPassed,
            Instant lastActivityAt) {
    }
}
