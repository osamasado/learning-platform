package com.learningplatform.backend.admin;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public record CreateUserRequest(
        @NotBlank @Email String email,
        @NotBlank String fullName,
        @NotBlank @Pattern(regexp = "^(admin|teacher|student)$", message = "role must be one of: admin, teacher, student") String role,
        @NotBlank @Pattern(regexp = "^(en|ar|de)$", message = "locale must be one of: en, ar, de") String locale) {
}
