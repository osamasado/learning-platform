package com.learningplatform.backend.assignment;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * A teacher's grade for an attempt. Everything is optional but at least one part must be present: a
 * {@code null} score or feedback leaves the stored value unchanged, blank feedback clears it. An answer
 * score can be set for any answered question, including auto-graded ones (an override); it cannot exceed
 * the question's points.
 */
public record GradeAttemptRequest(
        @Size(max = 100) List<@Valid AnswerGrade> answers,
        @Size(max = 5000) String feedback) {

    public record AnswerGrade(
            @NotNull UUID questionId,
            @DecimalMin("0") @Digits(integer = 4, fraction = 2) BigDecimal score,
            @Size(max = 5000) String feedback) {
    }
}
