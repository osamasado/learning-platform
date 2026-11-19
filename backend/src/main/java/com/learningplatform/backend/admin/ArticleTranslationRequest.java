package com.learningplatform.backend.admin;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record ArticleTranslationRequest(
        @NotBlank @Pattern(regexp = "^(en|ar|de)$", message = "locale must be one of: en, ar, de") String locale,
        @NotBlank @Size(max = 200) String title,
        @NotBlank @Size(max = 400) String excerpt,
        @NotBlank String body) {
}
