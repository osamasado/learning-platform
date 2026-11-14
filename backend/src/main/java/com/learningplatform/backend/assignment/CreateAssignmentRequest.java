package com.learningplatform.backend.assignment;

import java.time.Instant;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** New assignments always start as drafts. Defaults: one attempt, highest score counts, not required, 50 percent to pass. */
public record CreateAssignmentRequest(
        @NotBlank @Size(max = 255) String title,
        @Size(max = 20000) String instructions,
        Instant dueAt,
        @Min(1) @Max(100) Integer maxAttempts,
        @Pattern(regexp = "^(highest|latest)$", message = "attemptScoring must be one of: highest, latest")
        String attemptScoring,
        Boolean requiredToUnlock,
        @Min(0) @Max(100) Integer passPercentage) {
}
