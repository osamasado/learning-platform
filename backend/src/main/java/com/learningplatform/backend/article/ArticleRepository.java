package com.learningplatform.backend.article;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ArticleRepository extends JpaRepository<Article, UUID> {

    @Query("SELECT DISTINCT a FROM Article a LEFT JOIN FETCH a.translations "
            + "WHERE a.status = :status ORDER BY a.publishedOn DESC")
    List<Article> findByStatusWithTranslations(@Param("status") String status);

    @Query("SELECT a FROM Article a LEFT JOIN FETCH a.translations "
            + "WHERE a.slug = :slug AND a.status = :status")
    Optional<Article> findBySlugAndStatusWithTranslations(@Param("slug") String slug, @Param("status") String status);

    @Query("SELECT DISTINCT a FROM Article a LEFT JOIN FETCH a.translations ORDER BY a.publishedOn DESC")
    List<Article> findAllWithTranslations();

    @Query("SELECT a FROM Article a LEFT JOIN FETCH a.translations WHERE a.id = :id")
    Optional<Article> findByIdWithTranslations(@Param("id") UUID id);

    boolean existsBySlug(String slug);

    boolean existsBySlugAndIdNot(String slug, UUID id);
}
