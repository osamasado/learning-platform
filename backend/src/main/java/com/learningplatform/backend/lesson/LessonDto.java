package com.learningplatform.backend.lesson;

import java.time.Instant;
import java.util.UUID;

public record LessonDto(
        UUID id,
        UUID courseId,
        String title,
        String description,
        int sequenceNumber,
        Instant startsAt,
        Instant endsAt,
        String meetingUrl,
        String status,
        String availabilityMode,
        UUID replacesLessonId,
        Instant cancelledAt,
        String cancellationReason,
        long version,
        Instant createdAt,
        Instant updatedAt) {
}
