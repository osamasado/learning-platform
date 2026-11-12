package com.learningplatform.backend.lesson;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

public record CreateLessonContentRequest(
        @NotBlank @Pattern(regexp = "^(text|video|audio|document|link)$",
                message = "contentType must be one of: text, video, audio, document, link") String contentType,
        @NotBlank @Size(max = 255) String title,
        @Size(max = 100000) String bodyText,
        @Size(max = 2048) @Pattern(regexp = "^https://.+", message = "resourceUrl must be an https URL") String resourceUrl,
        @PositiveOrZero Integer sortOrder) {
}
