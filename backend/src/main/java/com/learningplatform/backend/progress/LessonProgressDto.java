package com.learningplatform.backend.progress;

import java.time.Instant;
import java.util.UUID;

public record LessonProgressDto(UUID lessonId, String status, Instant openedAt, Instant completedAt) {
}
