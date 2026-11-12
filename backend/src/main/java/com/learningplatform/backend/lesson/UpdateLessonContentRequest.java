package com.learningplatform.backend.lesson;

import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

/** PATCH semantics: only non-null fields are applied; the content type cannot change (delete and re-add). */
public record UpdateLessonContentRequest(
        @Size(min = 1, max = 255) String title,
        @Size(max = 100000) String bodyText,
        @Size(max = 2048) @Pattern(regexp = "^https://.+", message = "resourceUrl must be an https URL") String resourceUrl,
        @PositiveOrZero Integer sortOrder) {
}
