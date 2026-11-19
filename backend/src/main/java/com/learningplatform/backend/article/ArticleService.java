package com.learningplatform.backend.article;

import java.util.List;
import java.util.NoSuchElementException;

import org.springframework.stereotype.Service;

import com.learningplatform.backend.common.ContentLocale;

import lombok.RequiredArgsConstructor;

/** Public articles; text is served in the requested locale, falling back to English. */
@Service
@RequiredArgsConstructor
public class ArticleService {

    private final ArticleRepository articleRepository;

    public List<ArticleSummaryDto> listPublishedArticles(String locale) {
        return articleRepository.findByStatusWithTranslations(ArticleStatus.PUBLISHED).stream()
                .map(article -> toSummaryDto(article, locale))
                .toList();
    }

    public ArticleDetailDto getBySlug(String slug, String locale) {
        Article article = articleRepository.findBySlugAndStatusWithTranslations(slug, ArticleStatus.PUBLISHED)
                .orElseThrow(() -> new NoSuchElementException("No article found with slug '" + slug + "'"));
        return toDetailDto(article, locale);
    }

    private ArticleTranslation translationOf(Article article, String locale) {
        return ContentLocale.pick(article.getTranslations(), ArticleTranslation::getLocale, locale)
                .orElseThrow(() -> new IllegalStateException(
                        "Article '" + article.getSlug() + "' has no translations"));
    }

    private ArticleSummaryDto toSummaryDto(Article article, String locale) {
        ArticleTranslation translation = translationOf(article, locale);
        return new ArticleSummaryDto(article.getSlug(), translation.getTitle(), translation.getExcerpt(),
                article.getPublishedOn());
    }

    private ArticleDetailDto toDetailDto(Article article, String locale) {
        ArticleTranslation translation = translationOf(article, locale);
        return new ArticleDetailDto(article.getSlug(), translation.getTitle(), translation.getExcerpt(),
                translation.getBody(), article.getPublishedOn());
    }
}
