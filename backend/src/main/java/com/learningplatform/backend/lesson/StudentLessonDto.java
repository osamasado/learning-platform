package com.learningplatform.backend.lesson;

import java.time.Instant;
import java.util.UUID;

/**
 * A lesson as a student sees it in a course listing. {@code lockReason} is one of
 * {@code cancelled}, {@code not_started}, {@code no_start_time}, {@code previous_lesson_incomplete},
 * {@code required_assignment_not_passed} and is null when the lesson is unlocked. {@code progressStatus} is the student's own progress:
 * {@code not_started}, {@code in_progress}, or {@code completed}. Meeting links and content are never part of the listing.
 */
public record StudentLessonDto(
        UUID id,
        UUID courseId,
        String title,
        String description,
        int sequenceNumber,
        Instant startsAt,
        Instant endsAt,
        String status,
        String availabilityMode,
        boolean locked,
        String lockReason,
        String progressStatus) {
}
