package com.learningplatform.backend.admin;

import java.time.Instant;
import java.util.UUID;

public record AdminEnrollmentDto(
        UUID id,
        UUID courseId,
        String courseSlug,
        UUID studentId,
        String studentEmail,
        String studentFullName,
        String status,
        Instant enrolledAt,
        Instant activatedAt,
        Instant createdAt,
        Instant updatedAt) {
}
