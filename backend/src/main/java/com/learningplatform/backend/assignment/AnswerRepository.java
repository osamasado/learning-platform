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

    @Query("SELECT a FROM Answer a WHERE a.attempt.id = :attemptId AND a.question.id = :questionId")
    Optional<Answer> findByAttemptIdAndQuestionId(@Param("attemptId") UUID attemptId,
            @Param("questionId") UUID questionId);
}
