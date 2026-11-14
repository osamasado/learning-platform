package com.learningplatform.backend.assignment;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AssignmentAttemptRepository extends JpaRepository<AssignmentAttempt, UUID> {

    @Query("SELECT a FROM AssignmentAttempt a WHERE a.assignment.id = :assignmentId "
            + "AND a.enrollment.id = :enrollmentId ORDER BY a.attemptNumber")
    List<AssignmentAttempt> findByAssignmentAndEnrollment(@Param("assignmentId") UUID assignmentId,
            @Param("enrollmentId") UUID enrollmentId);

    @Query("SELECT a FROM AssignmentAttempt a WHERE a.assignment.id = :assignmentId "
            + "AND a.enrollment.id = :enrollmentId AND a.status = 'in_progress'")
    Optional<AssignmentAttempt> findOpenAttempt(@Param("assignmentId") UUID assignmentId,
            @Param("enrollmentId") UUID enrollmentId);

    @Query("SELECT COUNT(a) FROM AssignmentAttempt a WHERE a.assignment.id = :assignmentId "
            + "AND a.enrollment.id = :enrollmentId")
    long countByAssignmentAndEnrollment(@Param("assignmentId") UUID assignmentId,
            @Param("enrollmentId") UUID enrollmentId);

    @Query("SELECT COALESCE(MAX(a.attemptNumber), 0) FROM AssignmentAttempt a WHERE a.assignment.id = :assignmentId "
            + "AND a.enrollment.id = :enrollmentId")
    int maxAttemptNumber(@Param("assignmentId") UUID assignmentId, @Param("enrollmentId") UUID enrollmentId);

    @Query("SELECT a FROM AssignmentAttempt a WHERE a.assignment.id = :assignmentId AND a.status IN :statuses "
            + "ORDER BY a.submittedAt, a.id")
    List<AssignmentAttempt> findByAssignmentAndStatuses(@Param("assignmentId") UUID assignmentId,
            @Param("statuses") List<String> statuses);

    @Query("SELECT a.assignment.id FROM AssignmentAttempt a WHERE a.id = :attemptId")
    Optional<UUID> findAssignmentIdById(@Param("attemptId") UUID attemptId);

    /** Attempts waiting for a teacher in the given course. */
    @Query("SELECT COUNT(a) FROM AssignmentAttempt a WHERE a.status = 'submitted' "
            + "AND a.assignment.lesson.course.id = :courseId")
    long countSubmittedByCourseId(@Param("courseId") UUID courseId);

    /** Oldest-first page of attempts waiting for a teacher in any of the courses. */
    @Query("SELECT a FROM AssignmentAttempt a WHERE a.status = 'submitted' "
            + "AND a.assignment.lesson.course.id IN :courseIds ORDER BY a.submittedAt, a.id")
    List<AssignmentAttempt> findSubmittedByCourseIds(@Param("courseIds") List<UUID> courseIds,
            org.springframework.data.domain.Pageable pageable);

    boolean existsByAssignmentId(UUID assignmentId);
}
