package com.learningplatform.backend.trial;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

public record TrialBookingRequest(
        @NotBlank String fullName,
        @NotBlank @Email String email,
        @NotBlank String interestedCourseSlug,
        String message) {
}
