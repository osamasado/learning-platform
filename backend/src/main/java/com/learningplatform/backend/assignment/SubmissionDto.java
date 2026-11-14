package com.learningplatform.backend.assignment;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/** One row of the teacher's submissions list; {@code pendingAnswers} counts answers still waiting for a score. */
public record SubmissionDto(
        UUID attemptId,
        int attemptNumber,
        String status,
        TeacherAttemptDto.StudentRef student,
        Instant submittedAt,
        BigDecimal score,
        BigDecimal maxScore,
        Instant gradedAt,
        int pendingAnswers) {
}
