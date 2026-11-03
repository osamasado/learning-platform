package com.learningplatform.backend.admin;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record AdminCourseDto(
        UUID id,
        String slug,
        String status,
        String level,
        String language,
        int durationWeeks,
        List<String> syllabusHighlights,
        List<CourseTranslationDto> translations,
        Instant createdAt,
        Instant updatedAt) {
}
