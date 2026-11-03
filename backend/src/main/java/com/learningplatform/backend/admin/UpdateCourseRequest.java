package com.learningplatform.backend.admin;

import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;

public record UpdateCourseRequest(
        @NotBlank @Pattern(regexp = "^[a-z0-9]{1,160}(-[a-z0-9]{1,160}){0,80}$",
                message = "slug must be lowercase letters, digits, and hyphens only") String slug,
        @NotBlank @Pattern(regexp = "^(draft|published)$",
                message = "status must be one of: draft, published") String status,
        @NotBlank String level,
        @NotBlank String language,
        @Positive int durationWeeks,
        List<String> syllabusHighlights,
        @NotEmpty List<@Valid CourseTranslationRequest> translations) {
}
