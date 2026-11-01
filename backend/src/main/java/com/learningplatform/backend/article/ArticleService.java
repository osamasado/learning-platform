package com.learningplatform.backend.article;

import java.util.List;
import java.util.NoSuchElementException;

import org.springframework.stereotype.Service;

import lombok.RequiredArgsConstructor;

/**
 * TODO(Phase 7 i18n, issue #8): this service only ever reads the "en"
 * translation. Once locale support lands, accept the requested locale
 * instead of hardcoding {@link #DEFAULT_LOCALE}.
 */
@Service
@RequiredArgsConstructor
public class ArticleService {

    private static final String DEFAULT_LOCALE = "en";

    private final ArticleRepository articleRepository;

    public List<ArticleSummaryDto> listPublishedArticles() {
        return articleRepository.findByStatusWithTranslations(ArticleStatus.PUBLISHED).stream()
                .map(this::toSummaryDto)
                .toList();
    }

    public ArticleDetailDto getBySlug(String slug) {
        Article article = articleRepository.findBySlugAndStatusWithTranslations(slug, ArticleStatus.PUBLISHED)
                .orElseThrow(() -> new NoSuchElementException("No article found with slug '" + slug + "'"));
        return toDetailDto(article);
    }

    private ArticleTranslation translationOf(Article article) {
        return article.getTranslations().stream()
                .filter(t -> t.getLocale().equals(DEFAULT_LOCALE))
                .findFirst()
                .orElseThrow(() -> new IllegalStateException(
                        "Article '" + article.getSlug() + "' has no '" + DEFAULT_LOCALE + "' translation"));
    }

    private ArticleSummaryDto toSummaryDto(Article article) {
        ArticleTranslation translation = translationOf(article);
        return new ArticleSummaryDto(article.getSlug(), translation.getTitle(), translation.getExcerpt(),
                article.getPublishedOn());
    }

    private ArticleDetailDto toDetailDto(Article article) {
        ArticleTranslation translation = translationOf(article);
        return new ArticleDetailDto(article.getSlug(), translation.getTitle(), translation.getExcerpt(),
                translation.getBody(), article.getPublishedOn());
    }
}
