package com.learningplatform.backend.admin;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public record CourseTranslationRequest(
        @NotBlank @Pattern(regexp = "^(en|ar|de)$", message = "locale must be one of: en, ar, de") String locale,
        @NotBlank String title,
        @NotBlank String description) {
}
