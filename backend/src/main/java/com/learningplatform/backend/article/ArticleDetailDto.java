package com.learningplatform.backend.article;

import java.time.LocalDate;

public record ArticleDetailDto(
        String slug,
        String title,
        String excerpt,
        String body,
        LocalDate publishedOn) {
}
