package com.learningplatform.backend.lesson;

import java.time.Instant;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** Schedule for a makeup lesson; title and meeting link default to the cancelled lesson's. */
public record MakeupLessonRequest(
        @NotNull Instant startsAt,
        @NotNull Instant endsAt,
        @Size(min = 1, max = 255) String title,
        @Size(max = 2048) @Pattern(regexp = "^https://.+", message = "meetingUrl must be an https URL") String meetingUrl) {
}
