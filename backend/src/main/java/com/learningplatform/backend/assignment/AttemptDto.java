package com.learningplatform.backend.assignment;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * A student's attempt with the answers saved so far. {@code score}, {@code maxScore}, and the per-answer
 * {@code correct} and {@code score} are filled in only once the attempt is fully graded; before that they
 * are null, and so is the teacher feedback (on the attempt and per answer). Answer keys are never included.
 */
public record AttemptDto(
        UUID id,
        UUID assignmentId,
        int attemptNumber,
        String status,
        Instant startedAt,
        Instant submittedAt,
        Integer durationSeconds,
        BigDecimal score,
        BigDecimal maxScore,
        String feedback,
        List<AnswerDto> answers) {

    /** {@code mediaAssetId} and {@code fileName} describe an uploaded file; fetch it via a signed URL. */
    public record AnswerDto(UUID questionId, List<UUID> selectedOptionIds, String textResponse, UUID mediaAssetId,
            String fileName, Boolean correct, BigDecimal score, String feedback) {
    }
}
