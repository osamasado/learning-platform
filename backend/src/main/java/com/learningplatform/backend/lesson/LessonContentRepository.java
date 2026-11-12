package com.learningplatform.backend.lesson;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface LessonContentRepository extends JpaRepository<LessonContent, UUID> {

    @Query("SELECT c FROM LessonContent c WHERE c.lesson.id = :lessonId ORDER BY c.sortOrder, c.createdAt")
    List<LessonContent> findByLessonId(@Param("lessonId") UUID lessonId);

    Optional<LessonContent> findByIdAndLessonId(UUID id, UUID lessonId);
}
