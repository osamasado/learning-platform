package com.learningplatform.backend.course;

import java.util.UUID;

/** A course a teacher is assigned to; {@code title} is localized to the teacher's locale when available. */
public record TeacherCourseDto(
        UUID id,
        String slug,
        String title,
        String status,
        String level,
        String language,
        int durationWeeks) {
}
