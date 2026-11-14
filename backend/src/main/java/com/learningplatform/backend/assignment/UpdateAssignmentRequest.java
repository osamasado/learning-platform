package com.learningplatform.backend.assignment;

import java.time.Instant;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** PATCH semantics: only non-null fields are applied (so a due date cannot be cleared once set). */
public record UpdateAssignmentRequest(
        @Size(min = 1, max = 255) String title,
        @Size(max = 20000) String instructions,
        Instant dueAt,
        @Min(1) @Max(100) Integer maxAttempts,
        @Pattern(regexp = "^(highest|latest)$", message = "attemptScoring must be one of: highest, latest")
        String attemptScoring,
        Boolean requiredToUnlock,
        @Min(0) @Max(100) Integer passPercentage,
        @Pattern(regexp = "^(draft|published)$", message = "status must be one of: draft, published")
        String status) {
}
