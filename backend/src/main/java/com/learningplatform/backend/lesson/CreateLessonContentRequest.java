package com.learningplatform.backend.lesson;

import java.util.UUID;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

/**
 * Text content needs {@code bodyText}; link content needs {@code resourceUrl}; video, audio, and
 * document content need exactly one of {@code resourceUrl} or an uploaded {@code mediaAssetId}.
 */
public record CreateLessonContentRequest(
        @NotBlank @Pattern(regexp = "^(text|video|audio|document|link)$",
                message = "contentType must be one of: text, video, audio, document, link") String contentType,
        @NotBlank @Size(max = 255) String title,
        @Size(max = 100000) String bodyText,
        @Size(max = 2048) @Pattern(regexp = "^https://.+", message = "resourceUrl must be an https URL") String resourceUrl,
        UUID mediaAssetId,
        @PositiveOrZero Integer sortOrder) {
}
