package com.learningplatform.backend.course;

public record CourseSummaryDto(
        String slug,
        String title,
        String description,
        String level,
        String language,
        int durationWeeks) {
}
