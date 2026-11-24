package com.learningplatform.backend.admin;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public record UpdateTrialBookingStatusRequest(
        @NotBlank
        @Pattern(regexp = "new|contacted|converted|cancelled",
                message = "must be one of: new, contacted, converted, cancelled")
        String status) {
}
