package com.learningplatform.backend.lesson;

import java.time.Instant;
import java.util.UUID;

/** One entry in an admin or teacher calendar view. */
public record CalendarLessonDto(
        UUID id,
        UUID courseId,
        String courseSlug,
        String title,
        int sequenceNumber,
        Instant startsAt,
        Instant endsAt,
        String status) {
}
