package com.learningplatform.backend.lesson;

import java.util.UUID;

public record LessonContentDto(
        UUID id,
        UUID lessonId,
        String contentType,
        String title,
        String bodyText,
        String resourceUrl,
        int sortOrder) {
}
