package com.learningplatform.backend.assignment;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Set;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.learningplatform.backend.audit.AuditService;
import com.learningplatform.backend.common.InvalidRequestException;
import com.learningplatform.backend.security.User;

import lombok.RequiredArgsConstructor;

/**
 * Teacher side of grading (CLAUDE.md section 6 and 7). Callers verify the teacher is assigned to the
 * attempt's course first (see {@link AssignmentAccess}).
 *
 * <p>Rules: only submitted or graded attempts can be graded (an open attempt is still the student's).
 * A teacher can score any answered question, so manual questions get their first score and auto-graded
 * ones can be overridden. Unanswered questions have nothing to score. The attempt score is always the sum
 * of its answer scores; the attempt becomes {@code graded} once every answer has a score, and a graded
 * attempt can be adjusted again. Every call is written to the audit log in the same transaction.
 */
@Service
@RequiredArgsConstructor
public class GradingService {

    static final String ACTION_GRADED = "attempt_graded";
    static final String ACTION_REGRADED = "attempt_regraded";
    static final String ENTITY_TYPE = "assignment_attempt";

    private final AssignmentAttemptRepository attemptRepository;
    private final QuestionRepository questionRepository;
    private final AnswerRepository answerRepository;
    private final AuditService auditService;

    @Transactional(readOnly = true)
    public List<SubmissionDto> listSubmissions(UUID assignmentId, String status) {
        List<String> statuses = status == null ? List.of(AttemptStatus.SUBMITTED, AttemptStatus.GRADED)
                : List.of(status);
        if (!List.of(AttemptStatus.SUBMITTED, AttemptStatus.GRADED).containsAll(statuses)) {
            throw new InvalidRequestException("status must be 'submitted' or 'graded'.");
        }
        BigDecimal maxScore = maxScore(questionRepository.findByAssignmentId(assignmentId));
        return attemptRepository.findByAssignmentAndStatuses(assignmentId, statuses).stream()
                .map(attempt -> new SubmissionDto(attempt.getId(), attempt.getAttemptNumber(), attempt.getStatus(),
                        studentRef(attempt), attempt.getSubmittedAt(), attempt.getScore(), maxScore,
                        attempt.getGradedAt(), pendingAnswers(answerRepository.findByAttemptId(attempt.getId()))))
                .toList();
    }

    @Transactional(readOnly = true)
    public TeacherAttemptDto getAttempt(UUID attemptId) {
        return toDto(requireGradableAttempt(attemptId));
    }

    @Transactional
    public TeacherAttemptDto grade(User teacher, UUID attemptId, GradeAttemptRequest request) {
        AssignmentAttempt attempt = requireGradableAttempt(attemptId);
        boolean noAnswers = request.answers() == null || request.answers().isEmpty();
        if (noAnswers && request.feedback() == null) {
            throw new InvalidRequestException("Provide at least one answer grade or attempt feedback.");
        }

        Map<UUID, Question> questions = new HashMap<>();
        questionRepository.findByAssignmentId(attempt.getAssignment().getId())
                .forEach(q -> questions.put(q.getId(), q));
        List<Answer> answers = answerRepository.findByAttemptId(attemptId);
        Map<UUID, Answer> answerByQuestion = new HashMap<>();
        answers.forEach(a -> answerByQuestion.put(a.getQuestion().getId(), a));

        // Validate every entry before changing anything.
        Set<UUID> seen = new HashSet<>();
        if (!noAnswers) {
            for (GradeAttemptRequest.AnswerGrade grade : request.answers()) {
                if (!seen.add(grade.questionId())) {
                    throw new InvalidRequestException("Question " + grade.questionId() + " appears more than once.");
                }
                Question question = questions.get(grade.questionId());
                if (question == null) {
                    throw new InvalidRequestException(
                            "Question " + grade.questionId() + " does not belong to this assignment.");
                }
                if (!answerByQuestion.containsKey(grade.questionId())) {
                    throw new InvalidRequestException("The student did not answer question " + grade.questionId()
                            + ", so there is nothing to grade.");
                }
                if (grade.score() != null && grade.score().compareTo(question.getPoints()) > 0) {
                    throw new InvalidRequestException("The score for question " + grade.questionId()
                            + " cannot exceed its " + question.getPoints().stripTrailingZeros().toPlainString()
                            + " points.");
                }
                if (grade.score() == null && grade.feedback() == null) {
                    throw new InvalidRequestException(
                            "Provide a score or feedback for question " + grade.questionId() + ".");
                }
            }
        }

        Instant now = Instant.now();
        String previousStatus = attempt.getStatus();
        BigDecimal previousScore = attempt.getScore();
        int changed = 0;
        if (!noAnswers) {
            for (GradeAttemptRequest.AnswerGrade grade : request.answers()) {
                Answer answer = answerByQuestion.get(grade.questionId());
                Question question = questions.get(grade.questionId());
                if (grade.score() != null) {
                    BigDecimal score = grade.score().setScale(2, RoundingMode.HALF_UP);
                    answer.setScore(score);
                    answer.setCorrect(score.compareTo(question.getPoints()) == 0);
                }
                if (grade.feedback() != null) {
                    answer.setFeedback(blankToNull(grade.feedback()));
                }
                answer.setUpdatedAt(now);
                answerRepository.save(answer);
                changed++;
            }
        }
        if (request.feedback() != null) {
            attempt.setFeedback(blankToNull(request.feedback()));
        }

        BigDecimal total = answers.stream().map(Answer::getScore).filter(s -> s != null)
                .reduce(BigDecimal.ZERO, BigDecimal::add).setScale(2, RoundingMode.HALF_UP);
        attempt.setScore(total);
        attempt.setGraderId(teacher.getId());
        if (pendingAnswers(answers) == 0) {
            attempt.setStatus(AttemptStatus.GRADED);
            attempt.setGradedAt(now);
        } else {
            attempt.setStatus(AttemptStatus.SUBMITTED);
            attempt.setGradedAt(null);
        }
        attempt.setUpdatedAt(now);
        attemptRepository.saveAndFlush(attempt);

        auditService.record(teacher.getId(),
                AttemptStatus.GRADED.equals(previousStatus) ? ACTION_REGRADED : ACTION_GRADED, ENTITY_TYPE,
                attemptId, "score " + (previousScore == null ? "none" : previousScore.toPlainString()) + " -> "
                        + total.toPlainString() + " of " + maxScore(questions.values()).toPlainString()
                        + "; status " + previousStatus + " -> " + attempt.getStatus()
                        + "; answers changed: " + changed + "; feedback " + (request.feedback() == null
                                ? "unchanged" : "updated"));
        return toDto(attempt);
    }

    private int pendingAnswers(List<Answer> answers) {
        return (int) answers.stream().filter(a -> a.getScore() == null).count();
    }

    private AssignmentAttempt requireGradableAttempt(UUID attemptId) {
        AssignmentAttempt attempt = attemptRepository.findById(attemptId)
                .orElseThrow(() -> new NoSuchElementException("No attempt found with id '" + attemptId + "'"));
        if (AttemptStatus.IN_PROGRESS.equals(attempt.getStatus())) {
            throw new InvalidRequestException("The student has not submitted this attempt yet.");
        }
        return attempt;
    }

    private TeacherAttemptDto toDto(AssignmentAttempt attempt) {
        List<Question> questions = questionRepository.findByAssignmentId(attempt.getAssignment().getId());
        Map<UUID, Answer> answers = new HashMap<>();
        answerRepository.findByAttemptId(attempt.getId()).forEach(a -> answers.put(a.getQuestion().getId(), a));
        List<TeacherAttemptDto.QuestionAnswer> rows = questions.stream().map(q -> {
            Answer a = answers.get(q.getId());
            if (a == null) {
                return new TeacherAttemptDto.QuestionAnswer(q.getId(), q.getQuestionType(), q.getPrompt(),
                        q.getPoints(), q.isAutoGraded(), false, List.of(), null, null, null, null, null, null);
            }
            return new TeacherAttemptDto.QuestionAnswer(q.getId(), q.getQuestionType(), q.getPrompt(), q.getPoints(),
                    q.isAutoGraded(), true,
                    a.getSelectedOptions().stream().sorted(java.util.Comparator.comparingInt(
                            QuestionOption::getSortOrder)).map(QuestionOption::getOptionText).toList(),
                    a.getTextResponse(), a.getMediaAsset() == null ? null : a.getMediaAsset().getId(),
                    a.getMediaAsset() == null ? null : a.getMediaAsset().getOriginalFilename(), a.getCorrect(),
                    a.getScore(), a.getFeedback());
        }).toList();
        return new TeacherAttemptDto(attempt.getId(), attempt.getAssignment().getId(), attempt.getAttemptNumber(),
                attempt.getStatus(), studentRef(attempt), attempt.getStartedAt(), attempt.getSubmittedAt(),
                attempt.getScore(), maxScore(questions), attempt.getGradedAt(), attempt.getGraderId(),
                attempt.getFeedback(), rows);
    }

    private TeacherAttemptDto.StudentRef studentRef(AssignmentAttempt attempt) {
        User student = attempt.getEnrollment().getStudent();
        return new TeacherAttemptDto.StudentRef(student.getId(), student.getFullName(), student.getEmail());
    }

    private BigDecimal maxScore(java.util.Collection<Question> questions) {
        return questions.stream().map(Question::getPoints).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private String blankToNull(String text) {
        return text.isBlank() ? null : text.strip();
    }
}
