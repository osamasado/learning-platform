package com.learningplatform.backend.assignment;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * An assignment as a student sees it: no answer keys, no correct flags, no accepted answers. Never build
 * this from {@link AssignmentDto}. {@code score} is the student's result by the assignment's scoring
 * policy over fully graded attempts (null when none is graded yet).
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
        BigDecimal score,
        List<Question> questions) {

    public record Question(UUID id, String questionType, String prompt, BigDecimal points, int sortOrder,
            List<Option> options) {
    }

    public record Option(UUID id, String text, int sortOrder) {
    }
}
