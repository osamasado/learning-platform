package com.learningplatform.backend.course;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface CourseRepository extends JpaRepository<Course, UUID> {

    @Query("SELECT DISTINCT c FROM Course c LEFT JOIN FETCH c.translations "
            + "WHERE c.status = :status ORDER BY c.slug")
    List<Course> findByStatusWithTranslations(@Param("status") String status);

    @Query("SELECT c FROM Course c LEFT JOIN FETCH c.translations "
            + "WHERE c.slug = :slug AND c.status = :status")
    Optional<Course> findBySlugAndStatusWithTranslations(@Param("slug") String slug, @Param("status") String status);

    Optional<Course> findBySlugAndStatus(String slug, String status);

    @Query("SELECT DISTINCT c FROM Course c LEFT JOIN FETCH c.translations ORDER BY c.slug")
    List<Course> findAllWithTranslations();

    @Query("SELECT c FROM Course c LEFT JOIN FETCH c.translations WHERE c.id = :id")
    Optional<Course> findByIdWithTranslations(@Param("id") UUID id);

    boolean existsBySlug(String slug);

    boolean existsBySlugAndIdNot(String slug, UUID id);
}
