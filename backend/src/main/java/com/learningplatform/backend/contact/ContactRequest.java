package com.learningplatform.backend.contact;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

public record ContactRequest(
        @NotBlank String fullName,
        @NotBlank @Email String email,
        @NotBlank String message) {
}
