package com.learningplatform.backend.assignment;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AssignmentRepository extends JpaRepository<Assignment, UUID> {

    @Query("SELECT a FROM Assignment a WHERE a.lesson.id = :lessonId ORDER BY a.createdAt, a.id")
    List<Assignment> findByLessonId(@Param("lessonId") UUID lessonId);

    /** Published assignments of a course with their lessons, in lesson order. */
    @Query("SELECT a FROM Assignment a JOIN FETCH a.lesson l WHERE l.course.id = :courseId "
            + "AND a.status = 'published' ORDER BY l.sequenceNumber, a.createdAt, a.id")
    List<Assignment> findPublishedByCourseId(@Param("courseId") UUID courseId);

    @Query("SELECT a.lesson.course.id FROM Assignment a WHERE a.id = :assignmentId")
    Optional<UUID> findCourseIdById(@Param("assignmentId") UUID assignmentId);
}
