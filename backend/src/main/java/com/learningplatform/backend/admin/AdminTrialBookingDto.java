package com.learningplatform.backend.admin;

import java.time.Instant;
import java.util.UUID;

public record AdminTrialBookingDto(
        UUID id,
        UUID courseId,
        String courseSlug,
        String fullName,
        String email,
        String message,
        String status,
        Instant createdAt) {
}
