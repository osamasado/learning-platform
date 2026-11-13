package com.learningplatform.backend.assignment;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AnswerRepository extends JpaRepository<Answer, UUID> {

    @Query("SELECT a FROM Answer a WHERE a.attempt.id = :attemptId ORDER BY a.question.sortOrder, a.createdAt")
    List<Answer> findByAttemptId(@Param("attemptId") UUID attemptId);

    /** Non-zero when the asset is an upload in an answer of one of the student's own attempts. */
    @Query("SELECT COUNT(a) FROM Answer a WHERE a.mediaAsset.id = :assetId "
            + "AND a.attempt.enrollment.student.id = :studentId")
    long countStudentAccessToAsset(@Param("assetId") UUID assetId, @Param("studentId") UUID studentId);

    /** Non-zero when the asset is an upload in an answer to an assignment of a course the teacher is assigned to. */
    @Query("SELECT COUNT(a) FROM Answer a WHERE a.mediaAsset.id = :assetId "
            + "AND a.attempt.assignment.lesson.course.id IN "
            + "(SELECT ct.course.id FROM CourseTeacher ct WHERE ct.teacher.id = :teacherId)")
    long countTeacherAccessToAsset(@Param("assetId") UUID assetId, @Param("teacherId") UUID teacherId);

    @Query("SELECT a FROM Answer a WHERE a.attempt.id = :attemptId AND a.question.id = :questionId")
    Optional<Answer> findByAttemptIdAndQuestionId(@Param("attemptId") UUID attemptId,
            @Param("questionId") UUID questionId);
}
