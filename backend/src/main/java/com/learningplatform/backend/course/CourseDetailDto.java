package com.learningplatform.backend.course;

import java.util.List;

public record CourseDetailDto(
        String slug,
        String title,
        String description,
        String level,
        String language,
        int durationWeeks,
        List<String> syllabusHighlights) {
}
