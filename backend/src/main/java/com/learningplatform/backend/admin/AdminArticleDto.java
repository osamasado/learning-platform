package com.learningplatform.backend.admin;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public record AdminArticleDto(
        UUID id,
        String slug,
        String status,
        LocalDate publishedOn,
        List<ArticleTranslationAdminDto> translations,
        Instant createdAt,
        Instant updatedAt) {
}
