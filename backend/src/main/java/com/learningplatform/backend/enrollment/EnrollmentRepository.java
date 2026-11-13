package com.learningplatform.backend.enrollment;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface EnrollmentRepository extends JpaRepository<Enrollment, UUID> {

    @Query("SELECT e FROM Enrollment e JOIN FETCH e.course JOIN FETCH e.student ORDER BY e.createdAt")
    List<Enrollment> findAllWithDetails();

    @Query("SELECT e FROM Enrollment e JOIN FETCH e.course JOIN FETCH e.student WHERE e.course.id = :courseId ORDER BY e.createdAt")
    List<Enrollment> findByCourseIdWithDetails(@Param("courseId") UUID courseId);

    @Query("SELECT e FROM Enrollment e JOIN FETCH e.course JOIN FETCH e.student WHERE e.student.id = :studentId ORDER BY e.createdAt")
    List<Enrollment> findByStudentIdWithDetails(@Param("studentId") UUID studentId);

    @Query("SELECT e FROM Enrollment e JOIN FETCH e.course JOIN FETCH e.student WHERE e.id = :id")
    Optional<Enrollment> findByIdWithDetails(@Param("id") UUID id);

    boolean existsByCourseIdAndStudentIdAndStatusNot(UUID courseId, UUID studentId, String status);

    /** Used by student endpoints to verify an active enrollment (CLAUDE.md section 6). */
    boolean existsByCourseIdAndStudentIdAndStatus(UUID courseId, UUID studentId, String status);

    /** The student's active enrollment in a course, which owns their lesson progress. */
    Optional<Enrollment> findByCourseIdAndStudentIdAndStatus(UUID courseId, UUID studentId, String status);
}
