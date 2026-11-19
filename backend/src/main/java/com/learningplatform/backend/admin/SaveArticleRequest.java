package com.learningplatform.backend.admin;

import java.time.LocalDate;
import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

/** Request body shared by article create (POST) and update (PATCH, full replacement). */
public record SaveArticleRequest(
        @NotBlank @Pattern(regexp = "^[a-z0-9]{1,160}(-[a-z0-9]{1,160}){0,80}$",
                message = "slug must be lowercase letters, digits, and hyphens only") String slug,
        @NotBlank @Pattern(regexp = "^(draft|published)$",
                message = "status must be one of: draft, published") String status,
        @NotNull LocalDate publishedOn,
        @NotEmpty List<@Valid ArticleTranslationRequest> translations) {
}
