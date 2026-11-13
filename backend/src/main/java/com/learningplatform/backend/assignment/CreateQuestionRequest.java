package com.learningplatform.backend.assignment;

import java.math.BigDecimal;
import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

/**
 * single_choice: 2-10 options, exactly one correct. multiple_choice: 2-10 options, at least one
 * correct. true_false: exactly two options, exactly one correct. short_text: no options; optional
 * {@code acceptedAnswers} (without them the question is graded by hand). file_upload and audio_upload: no options and no
 * accepted answers; the student uploads a file and a teacher grades it.
 */
public record CreateQuestionRequest(
        @NotBlank @Pattern(regexp = "^(single_choice|multiple_choice|true_false|short_text|file_upload|audio_upload)$",
                message = "questionType must be one of: single_choice, multiple_choice, true_false, short_text, file_upload, audio_upload")
        String questionType,
        @NotBlank @Size(max = 10000) String prompt,
        @NotNull @DecimalMin("0.01") @DecimalMax("1000") @Digits(integer = 4, fraction = 2) BigDecimal points,
        @PositiveOrZero Integer sortOrder,
        @Valid @Size(max = 10) List<QuestionOptionRequest> options,
        @Size(max = 20) List<@NotBlank @Size(max = 500) String> acceptedAnswers) {
}
