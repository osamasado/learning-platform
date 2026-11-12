package com.learningplatform.backend.lesson;

import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface LessonRepository extends JpaRepository<Lesson, UUID> {

    @Query("SELECT l FROM Lesson l WHERE l.course.id = :courseId ORDER BY l.sequenceNumber, l.createdAt")
    List<Lesson> findByCourseId(@Param("courseId") UUID courseId);

    @Query("SELECT l.course.id FROM Lesson l WHERE l.id = :lessonId")
    java.util.Optional<UUID> findCourseIdById(@Param("lessonId") UUID lessonId);

    /** Used to reject duplicate sequence numbers up front with a clear message (cancelled lessons free their slot). */
    boolean existsByCourseIdAndSequenceNumberAndStatusNot(UUID courseId, int sequenceNumber, String status);
}
