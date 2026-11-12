package com.learningplatform.backend.course;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface CourseTeacherRepository extends JpaRepository<CourseTeacher, UUID> {

    @Query("SELECT ct FROM CourseTeacher ct JOIN FETCH ct.teacher WHERE ct.course.id = :courseId ORDER BY ct.createdAt")
    List<CourseTeacher> findByCourseId(@Param("courseId") UUID courseId);

    @Query("SELECT ct.course FROM CourseTeacher ct WHERE ct.teacher.id = :teacherId ORDER BY ct.course.slug")
    List<Course> findCoursesByTeacherId(@Param("teacherId") UUID teacherId);

    boolean existsByCourseIdAndTeacherId(UUID courseId, UUID teacherId);

    Optional<CourseTeacher> findByCourseIdAndTeacherId(UUID courseId, UUID teacherId);

    /** Used by Phase 4+ {@code @PreAuthorize} checks that a teacher is assigned to a course. */
    boolean existsByTeacherIdAndCourseId(UUID teacherId, UUID courseId);
}
