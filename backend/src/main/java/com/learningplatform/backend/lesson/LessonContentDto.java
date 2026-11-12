package com.learningplatform.backend.lesson;

import java.util.UUID;

/** {@code mediaAssetId} is set for uploaded files: request a signed URL for it via {@code POST /media/{id}/signed-url}. */
public record LessonContentDto(
        UUID id,
        UUID lessonId,
        String contentType,
        String title,
        String bodyText,
        String resourceUrl,
        UUID mediaAssetId,
        int sortOrder) {
}
