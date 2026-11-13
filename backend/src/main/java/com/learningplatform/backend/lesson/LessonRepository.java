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

    // Calendar queries: half-open interval [from, to). Two course variants instead of an optional
    // parameter because a null UUID parameter cannot be typed reliably by PostgreSQL.
    @Query("SELECT l FROM Lesson l JOIN FETCH l.course WHERE l.startsAt >= :from AND l.startsAt < :to "
            + "ORDER BY l.startsAt, l.sequenceNumber")
    List<Lesson> findScheduledBetween(@Param("from") java.time.Instant from, @Param("to") java.time.Instant to);

    @Query("SELECT l FROM Lesson l JOIN FETCH l.course WHERE l.startsAt >= :from AND l.startsAt < :to "
            + "AND l.course.id = :courseId ORDER BY l.startsAt, l.sequenceNumber")
    List<Lesson> findScheduledBetweenForCourse(@Param("from") java.time.Instant from,
            @Param("to") java.time.Instant to, @Param("courseId") UUID courseId);

    @Query("SELECT l FROM Lesson l JOIN FETCH l.course WHERE l.startsAt >= :from AND l.startsAt < :to "
            + "AND l.course.id IN (SELECT ct.course.id FROM CourseTeacher ct WHERE ct.teacher.id = :teacherId) "
            + "ORDER BY l.startsAt, l.sequenceNumber")
    List<Lesson> findScheduledBetweenForTeacher(@Param("from") java.time.Instant from,
            @Param("to") java.time.Instant to, @Param("teacherId") UUID teacherId);

    /** Published lessons starting in (from, to]: the candidates for a reminder. Cancelled lessons are excluded. */
    @Query("SELECT l FROM Lesson l JOIN FETCH l.course WHERE l.status = 'published' "
            + "AND l.startsAt > :from AND l.startsAt <= :to ORDER BY l.startsAt, l.sequenceNumber")
    List<Lesson> findPublishedStartingBetween(@Param("from") java.time.Instant from,
            @Param("to") java.time.Instant to);

    /** A cancelled lesson may have only one live (non-cancelled) makeup at a time. */
    boolean existsByReplacesLessonIdAndStatusNot(UUID replacesLessonId, String status);

    /** Used to reject duplicate sequence numbers up front with a clear message (cancelled lessons free their slot). */
    boolean existsByCourseIdAndSequenceNumberAndStatusNot(UUID courseId, int sequenceNumber, String status);
}
