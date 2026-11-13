package com.learningplatform.backend.assignment;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** A student's attempt with the answers saved so far. Scores and correctness come with grading. */
public record AttemptDto(
        UUID id,
        UUID assignmentId,
        int attemptNumber,
        String status,
        Instant startedAt,
        Instant submittedAt,
        Integer durationSeconds,
        List<AnswerDto> answers) {

    public record AnswerDto(UUID questionId, List<UUID> selectedOptionIds, String textResponse) {
    }
}
