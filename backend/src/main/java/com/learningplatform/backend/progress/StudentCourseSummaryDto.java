package com.learningplatform.backend.progress;

import java.util.UUID;

import com.learningplatform.backend.lesson.StudentLessonDto;

/** One enrolled course on the student dashboard. {@code nextLesson} is null when nothing is open or left. */
public record StudentCourseSummaryDto(
        UUID courseId,
        String slug,
        String title,
        int totalLessons,
        int completedLessons,
        int percentComplete,
        StudentLessonDto nextLesson) {
}
