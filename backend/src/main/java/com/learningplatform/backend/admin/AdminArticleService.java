package com.learningplatform.backend.admin;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.UUID;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.learningplatform.backend.article.Article;
import com.learningplatform.backend.article.ArticleRepository;
import com.learningplatform.backend.article.ArticleStatus;
import com.learningplatform.backend.article.ArticleTranslation;
import com.learningplatform.backend.common.InvalidRequestException;

import lombok.RequiredArgsConstructor;

/** Admin-facing CRUD over {@code Article}/{@code ArticleTranslation}, including drafts. */
@Service
@RequiredArgsConstructor
public class AdminArticleService {

    private final ArticleRepository articleRepository;

    public List<AdminArticleDto> listArticles() {
        return articleRepository.findAllWithTranslations().stream().map(this::toDto).toList();
    }

    public AdminArticleDto getArticle(UUID id) {
        return toDto(findOrThrow(id));
    }

    @Transactional
    public AdminArticleDto createArticle(SaveArticleRequest request) {
        if (articleRepository.existsBySlug(request.slug())) {
            throw new InvalidRequestException("An article with this slug already exists.");
        }
        requireUniqueLocales(request);

        Article article = new Article();
        applyFields(article, request);
        Instant now = Instant.now();
        article.setCreatedAt(now);
        article.setUpdatedAt(now);
        article.setTranslations(toTranslations(article, request.translations()));

        return toDto(articleRepository.save(article));
    }

    @Transactional
    public AdminArticleDto updateArticle(UUID id, SaveArticleRequest request) {
        Article article = findOrThrow(id);
        if (!article.getSlug().equals(request.slug()) && articleRepository.existsBySlugAndIdNot(request.slug(), id)) {
            throw new InvalidRequestException("An article with this slug already exists.");
        }
        requireUniqueLocales(request);

        applyFields(article, request);
        article.setUpdatedAt(Instant.now());

        syncTranslations(article, request.translations());

        return toDto(articleRepository.save(article));
    }

    @Transactional
    public void deleteArticle(UUID id) {
        Article article = findOrThrow(id);
        if (!ArticleStatus.DRAFT.equals(article.getStatus())) {
            throw new InvalidRequestException("Published articles cannot be deleted; set them back to draft first.");
        }
        articleRepository.delete(article);
    }

    private void requireUniqueLocales(SaveArticleRequest request) {
        long distinct = request.translations().stream().map(ArticleTranslationRequest::locale).distinct().count();
        if (distinct != request.translations().size()) {
            throw new InvalidRequestException("Each locale may appear only once.");
        }
    }

    private void applyFields(Article article, SaveArticleRequest request) {
        article.setSlug(request.slug());
        article.setStatus(request.status());
        article.setPublishedOn(request.publishedOn());
    }

    /**
     * Updates matching locales in place, adds new ones and removes the rest. Clearing and
     * re-adding would make Hibernate insert before it deletes and trip the unique
     * (article_id, locale) constraint when a locale is kept.
     */
    private void syncTranslations(Article article, List<ArticleTranslationRequest> requests) {
        List<String> requestedLocales = requests.stream().map(ArticleTranslationRequest::locale).toList();
        article.getTranslations().removeIf(t -> !requestedLocales.contains(t.getLocale()));
        for (ArticleTranslationRequest r : requests) {
            ArticleTranslation existing = article.getTranslations().stream()
                    .filter(t -> t.getLocale().equals(r.locale())).findFirst().orElse(null);
            if (existing == null) {
                article.getTranslations().addAll(toTranslations(article, List.of(r)));
            } else {
                existing.setTitle(r.title());
                existing.setExcerpt(r.excerpt());
                existing.setBody(r.body());
            }
        }
    }

    private List<ArticleTranslation> toTranslations(Article article, List<ArticleTranslationRequest> requests) {
        // Mutable list: a later update calls clear() on Hibernate's PersistentBag.
        return requests.stream().map(r -> {
            ArticleTranslation translation = new ArticleTranslation();
            translation.setArticle(article);
            translation.setLocale(r.locale());
            translation.setTitle(r.title());
            translation.setExcerpt(r.excerpt());
            translation.setBody(r.body());
            return translation;
        }).collect(Collectors.toCollection(ArrayList::new));
    }

    private Article findOrThrow(UUID id) {
        return articleRepository.findByIdWithTranslations(id)
                .orElseThrow(() -> new NoSuchElementException("No article found with id '" + id + "'"));
    }

    private AdminArticleDto toDto(Article article) {
        List<ArticleTranslationAdminDto> translations = article.getTranslations().stream()
                .map(t -> new ArticleTranslationAdminDto(t.getLocale(), t.getTitle(), t.getExcerpt(), t.getBody()))
                .toList();
        return new AdminArticleDto(article.getId(), article.getSlug(), article.getStatus(), article.getPublishedOn(),
                translations, article.getCreatedAt(), article.getUpdatedAt());
    }
}
