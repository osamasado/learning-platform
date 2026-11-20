package com.learningplatform.backend.seo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.learningplatform.backend.article.Article;
import com.learningplatform.backend.article.ArticleRepository;
import com.learningplatform.backend.article.ArticleStatus;
import com.learningplatform.backend.course.Course;
import com.learningplatform.backend.course.CourseRepository;
import com.learningplatform.backend.course.CourseStatus;

class SitemapServiceTest {

    private final CourseRepository courses = mock(CourseRepository.class);
    private final ArticleRepository articles = mock(ArticleRepository.class);

    @Test
    void listsStaticPagesAndPublishedContentWithAbsoluteUrls() {
        Course course = mock(Course.class);
        when(course.getSlug()).thenReturn("german-a1");
        when(course.getUpdatedAt()).thenReturn(Instant.parse("2026-10-05T10:00:00Z"));
        Article article = mock(Article.class);
        when(article.getSlug()).thenReturn("new-term");
        when(article.getUpdatedAt()).thenReturn(Instant.parse("2026-11-02T08:00:00Z"));
        when(article.getPublishedOn()).thenReturn(LocalDate.of(2026, 11, 1));
        when(courses.findByStatusWithTranslations(CourseStatus.PUBLISHED)).thenReturn(List.of(course));
        when(articles.findByStatusWithTranslations(ArticleStatus.PUBLISHED)).thenReturn(List.of(article));

        String xml = new SitemapService(courses, articles, "https://example.org/").buildXml();

        assertThat(xml).contains("<loc>https://example.org/</loc>", "<loc>https://example.org/courses</loc>",
                "<loc>https://example.org/contact</loc>");
        assertThat(xml).contains("<loc>https://example.org/courses/german-a1</loc><lastmod>2026-10-05</lastmod>");
        assertThat(xml).contains("<loc>https://example.org/articles/new-term</loc><lastmod>2026-11-02</lastmod>");
        assertThat(xml).doesNotContain("/login").doesNotContain("/admin");
    }

    @Test
    void usesOnlyPublishedStatusQueries() {
        when(courses.findByStatusWithTranslations(CourseStatus.PUBLISHED)).thenReturn(List.of());
        when(articles.findByStatusWithTranslations(ArticleStatus.PUBLISHED)).thenReturn(List.of());

        String xml = new SitemapService(courses, articles, "https://example.org").buildXml();

        assertThat(xml).startsWith("<?xml").contains("<urlset").doesNotContain("/courses/");
    }
}
