package com.learningplatform.backend.lesson;

import java.time.Instant;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public record CreateLessonRequest(
        @NotBlank @Size(max = 255) String title,
        @Size(max = 10000) String description,
        @Positive int sequenceNumber,
        Instant startsAt,
        Instant endsAt,
        @Size(max = 2048) @Pattern(regexp = "^https://.+", message = "meetingUrl must be an https URL") String meetingUrl,
        @Pattern(regexp = "^(draft|published)$", message = "status must be one of: draft, published") String status,
        @Pattern(regexp = "^(sequential|scheduled|always)$",
                message = "availabilityMode must be one of: sequential, scheduled, always") String availabilityMode) {
}
