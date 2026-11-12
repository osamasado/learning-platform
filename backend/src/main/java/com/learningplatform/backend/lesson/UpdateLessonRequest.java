package com.learningplatform.backend.lesson;

import java.time.Instant;

import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

/** PATCH semantics: only non-null fields are applied. Cancellation is not done here (separate workflow). */
public record UpdateLessonRequest(
        @Size(min = 1, max = 255) String title,
        @Size(max = 10000) String description,
        @Positive Integer sequenceNumber,
        Instant startsAt,
        Instant endsAt,
        @Size(max = 2048) @Pattern(regexp = "^https://.+", message = "meetingUrl must be an https URL") String meetingUrl,
        @Pattern(regexp = "^(draft|published)$", message = "status must be one of: draft, published") String status,
        @Pattern(regexp = "^(sequential|scheduled|always)$",
                message = "availabilityMode must be one of: sequential, scheduled, always") String availabilityMode) {
}
