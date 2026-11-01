package com.learningplatform.backend.article;

import java.time.LocalDate;

public record ArticleSummaryDto(
        String slug,
        String title,
        String excerpt,
        LocalDate publishedOn) {
}
