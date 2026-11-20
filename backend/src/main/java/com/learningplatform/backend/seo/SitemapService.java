package com.learningplatform.backend.seo;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.util.HtmlUtils;

import com.learningplatform.backend.article.Article;
import com.learningplatform.backend.article.ArticleRepository;
import com.learningplatform.backend.article.ArticleStatus;
import com.learningplatform.backend.course.Course;
import com.learningplatform.backend.course.CourseRepository;
import com.learningplatform.backend.course.CourseStatus;

/** Builds the public sitemap: static pages plus every published course and article. */
@Service
public class SitemapService {

    private static final List<String> STATIC_PATHS = List.of("/", "/courses", "/articles", "/trial", "/contact");

    private final CourseRepository courseRepository;
    private final ArticleRepository articleRepository;
    private final String baseUrl;

    public SitemapService(CourseRepository courseRepository, ArticleRepository articleRepository,
            @Value("${app.public-base-url}") String baseUrl) {
        this.courseRepository = courseRepository;
        this.articleRepository = articleRepository;
        this.baseUrl = baseUrl.endsWith("/") ? baseUrl.substring(0, baseUrl.length() - 1) : baseUrl;
    }

    public String buildXml() {
        List<String[]> entries = new ArrayList<>();
        STATIC_PATHS.forEach(path -> entries.add(new String[] {path, null}));
        for (Course course : courseRepository.findByStatusWithTranslations(CourseStatus.PUBLISHED)) {
            entries.add(new String[] {"/courses/" + course.getSlug(), day(course.getUpdatedAt())});
        }
        for (Article article : articleRepository.findByStatusWithTranslations(ArticleStatus.PUBLISHED)) {
            LocalDate updated = article.getUpdatedAt() == null ? article.getPublishedOn()
                    : LocalDate.ofInstant(article.getUpdatedAt(), ZoneOffset.UTC);
            entries.add(new String[] {"/articles/" + article.getSlug(), updated.toString()});
        }

        StringBuilder xml = new StringBuilder("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n")
                .append("<urlset xmlns=\"http://www.sitemaps.org/schemas/sitemap/0.9\">\n");
        for (String[] entry : entries) {
            xml.append("  <url><loc>").append(HtmlUtils.htmlEscape(baseUrl + entry[0])).append("</loc>");
            if (entry[1] != null) {
                xml.append("<lastmod>").append(entry[1]).append("</lastmod>");
            }
            xml.append("</url>\n");
        }
        return xml.append("</urlset>\n").toString();
    }

    private static String day(Instant instant) {
        return instant == null ? null : LocalDate.ofInstant(instant, ZoneOffset.UTC).toString();
    }
}
