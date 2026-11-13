package com.learningplatform.backend.assignment;

import java.util.List;
import java.util.UUID;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Each entry replaces the stored answer for its question; questions not mentioned stay as they are.
 * Choice questions use {@code selectedOptionIds} (an empty list clears the answer), short-text questions
 * use {@code textResponse} (blank clears it).
 */
public record SaveAnswersRequest(
        @NotEmpty @Size(max = 100) List<@Valid AnswerInput> answers) {

    public record AnswerInput(
            @NotNull UUID questionId,
            @Size(max = 10) List<UUID> selectedOptionIds,
            @Size(max = 5000) String textResponse) {
    }
}
