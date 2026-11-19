package com.learningplatform.backend.article;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.NoSuchElementException;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.transaction.annotation.Transactional;

import com.learningplatform.backend.TestcontainersConfiguration;

/**
 * Exercises ArticleService against the real seeded Postgres data, covering
 * the summary/detail DTO mapping that isn't reachable through a mocked
 * controller test.
 */
@SpringBootTest
@Import(TestcontainersConfiguration.class)
@Transactional
class ArticleServiceTest {

    @Autowired
    private ArticleService articleService;

    @Test
    void listPublishedArticlesReturnsSeededArticles() {
        List<ArticleSummaryDto> articles = articleService.listPublishedArticles("en");

        assertEquals(2, articles.size());
        assertTrue(articles.stream().anyMatch(a -> a.slug().equals("new-term-starts-january")
                && a.title().equals("New Term Starts in January")));
    }

    @Test
    void getBySlugReturnsDetailWithBody() {
        ArticleDetailDto article = articleService.getBySlug("free-trial-lesson-offer", "en");

        assertEquals("Book a Free Trial Lesson", article.title());
        assertTrue(article.body().contains("free, no-obligation trial lesson"));
    }

    @Test
    void getBySlugWithUnknownSlugThrows() {
        assertThrows(NoSuchElementException.class, () -> articleService.getBySlug("does-not-exist", "en"));
    }

    @Test
    void getBySlugServesArabicAndGermanText() {
        assertEquals("احجز درسًا تجريبيًا مجانيًا", articleService.getBySlug("free-trial-lesson-offer", "ar").title());
        assertEquals("Buchen Sie eine kostenlose Probestunde",
                articleService.getBySlug("free-trial-lesson-offer", "de").title());
    }

    @Test
    void unsupportedOrMissingLocaleFallsBackToEnglish() {
        assertEquals("Book a Free Trial Lesson", articleService.getBySlug("free-trial-lesson-offer", "fr").title());
        assertEquals("Book a Free Trial Lesson", articleService.getBySlug("free-trial-lesson-offer", null).title());
    }
}
