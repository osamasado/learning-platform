package com.learningplatform.backend.assignment;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * An attempt as the grading teacher sees it: every question with the student's answer (or none), the
 * stored score, and feedback. Uploaded files are fetched through the signed-URL endpoint.
 */
public record TeacherAttemptDto(
        UUID id,
        UUID assignmentId,
        int attemptNumber,
        String status,
        StudentRef student,
        Instant startedAt,
        Instant submittedAt,
        BigDecimal score,
        BigDecimal maxScore,
        Instant gradedAt,
        UUID graderId,
        String feedback,
        List<QuestionAnswer> questions) {

    public record StudentRef(UUID id, String fullName, String email) {
    }

    public record QuestionAnswer(
            UUID questionId,
            String questionType,
            String prompt,
            BigDecimal points,
            boolean autoGraded,
            boolean answered,
            List<String> selectedOptions,
            String textResponse,
            UUID mediaAssetId,
            String fileName,
            Boolean correct,
            BigDecimal score,
            String feedback) {
    }
}
