package com.learningplatform.backend.progress;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface LessonProgressRepository extends JpaRepository<LessonProgress, UUID> {

    /**
     * Creates the "opened" row unless one exists. Done in SQL so two simultaneous first opens cannot
     * fail on the unique constraint.
     */
    @Modifying
    @Query(value = "INSERT INTO lesson_progress (enrollment_id, lesson_id, status, opened_at, created_at, updated_at) "
            + "VALUES (:enrollmentId, :lessonId, 'in_progress', :now, :now, :now) "
            + "ON CONFLICT (enrollment_id, lesson_id) DO NOTHING", nativeQuery = true)
    int insertIfAbsent(@Param("enrollmentId") UUID enrollmentId, @Param("lessonId") UUID lessonId,
            @Param("now") Instant now);

    Optional<LessonProgress> findByEnrollmentIdAndLessonId(UUID enrollmentId, UUID lessonId);

    @Query("SELECT lp FROM LessonProgress lp WHERE lp.enrollment.id = :enrollmentId")
    List<LessonProgress> findByEnrollmentId(@Param("enrollmentId") UUID enrollmentId);
}
