package com.learningplatform.backend.assignment;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Authoring view with answer keys, for teachers and admins only. {@code maxScore} is the sum of the
 * question points.
 */
public record AssignmentDto(
        UUID id,
        UUID lessonId,
        String title,
        String instructions,
        Instant dueAt,
        int maxAttempts,
        String attemptScoring,
        boolean requiredToUnlock,
        int passPercentage,
        String status,
        BigDecimal maxScore,
        List<QuestionDto> questions,
        long version,
        Instant createdAt,
        Instant updatedAt) {
}
