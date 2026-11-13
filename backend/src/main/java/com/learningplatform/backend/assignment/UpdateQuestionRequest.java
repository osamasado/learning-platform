package com.learningplatform.backend.assignment;

import java.math.BigDecimal;
import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

/**
 * PATCH semantics; the question type cannot change (delete and re-add). A non-null {@code options}
 * list replaces all options; a non-null {@code acceptedAnswers} list replaces the answer key.
 */
public record UpdateQuestionRequest(
        @Size(min = 1, max = 10000) String prompt,
        @DecimalMin("0.01") @DecimalMax("1000") @Digits(integer = 4, fraction = 2) BigDecimal points,
        @PositiveOrZero Integer sortOrder,
        @Valid @Size(max = 10) List<QuestionOptionRequest> options,
        @Size(max = 20) List<@NotBlank @Size(max = 500) String> acceptedAnswers) {
}
