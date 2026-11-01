package com.learningplatform.backend.article;

import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;

import org.springframework.stereotype.Service;

/**
 * TODO(Phase 7 CMS): replace this in-memory list with PostgreSQL-backed
 * `articles`/`article_translations` tables and admin authoring once the CMS
 * is built. This seed data exists only to support the public-site demo.
 */
@Service
public class ArticleService {

    private final Map<String, ArticleDetailDto> articlesBySlug = new LinkedHashMap<>();

    public ArticleService() {
        seed("new-term-starts-january",
                "New Term Starts in January",
                "Enrollment is now open for our January term across all languages.",
                "We're excited to open enrollment for the January term. Classes are available in Arabic, "
                        + "English, and German, across beginner through advanced levels. Spots are limited "
                        + "in each cohort to keep class sizes small and conversation-focused.",
                LocalDate.of(2026, 11, 1));
        seed("free-trial-lesson-offer",
                "Book a Free Trial Lesson",
                "Not sure which course fits you best? Book a free trial lesson with one of our teachers.",
                "Choosing the right course can be hard. That's why every prospective student can book a "
                        + "free, no-obligation trial lesson with one of our teachers before enrolling.",
                LocalDate.of(2026, 10, 15));
    }

    private void seed(String slug, String title, String excerpt, String body, LocalDate publishedOn) {
        articlesBySlug.put(slug, new ArticleDetailDto(slug, title, excerpt, body, publishedOn));
    }

    public List<ArticleSummaryDto> listPublishedArticles() {
        return articlesBySlug.values().stream()
                .map(a -> new ArticleSummaryDto(a.slug(), a.title(), a.excerpt(), a.publishedOn()))
                .toList();
    }

    public ArticleDetailDto getBySlug(String slug) {
        ArticleDetailDto article = articlesBySlug.get(slug);
        if (article == null) {
            throw new NoSuchElementException("No article found with slug '" + slug + "'");
        }
        return article;
    }
}
