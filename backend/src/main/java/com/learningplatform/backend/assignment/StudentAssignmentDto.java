package com.learningplatform.backend.assignment;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * An assignment as a student sees it: no answer keys, no correct flags, no accepted answers. Never build
 * this from {@link AssignmentDto}.
 */
public record StudentAssignmentDto(
        UUID id,
        UUID lessonId,
        String title,
        String instructions,
        Instant dueAt,
        int maxAttempts,
        long attemptsUsed,
        boolean requiredToUnlock,
        BigDecimal maxScore,
        List<Question> questions) {

    public record Question(UUID id, String questionType, String prompt, BigDecimal points, int sortOrder,
            List<Option> options) {
    }

    public record Option(UUID id, String text, int sortOrder) {
    }
}
