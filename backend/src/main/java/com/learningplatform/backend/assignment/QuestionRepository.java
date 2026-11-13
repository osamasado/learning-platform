package com.learningplatform.backend.assignment;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface QuestionRepository extends JpaRepository<Question, UUID> {

    @Query("SELECT q FROM Question q WHERE q.assignment.id = :assignmentId ORDER BY q.sortOrder, q.createdAt, q.id")
    List<Question> findByAssignmentId(@Param("assignmentId") UUID assignmentId);

    @Query("SELECT q FROM Question q WHERE q.id = :questionId AND q.assignment.id = :assignmentId")
    Optional<Question> findByIdAndAssignmentId(@Param("questionId") UUID questionId,
            @Param("assignmentId") UUID assignmentId);

    long countByAssignmentId(UUID assignmentId);
}
