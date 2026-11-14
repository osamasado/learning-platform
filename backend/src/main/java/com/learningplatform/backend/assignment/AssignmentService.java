package com.learningplatform.backend.assignment;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.learningplatform.backend.common.InvalidRequestException;
import com.learningplatform.backend.lesson.Lesson;
import com.learningplatform.backend.lesson.LessonRepository;
import com.learningplatform.backend.lesson.LessonStatus;

import lombok.RequiredArgsConstructor;

/**
 * Assignment and question authoring shared by the admin and teacher APIs. Authorization (role and
 * teacher-course assignment) is enforced by the callers; this service enforces the data rules.
 *
 * <p>Once a student has started an attempt, the structure is frozen: questions, options, and points
 * cannot change, the assignment cannot be unpublished or deleted. Title, instructions, due date, attempt
 * limit, and the unlock flag can still be edited.
 */
@Service
@RequiredArgsConstructor
public class AssignmentService {

    private static final int MIN_OPTIONS = 2;

    private final AssignmentRepository assignmentRepository;
    private final QuestionRepository questionRepository;
    private final LessonRepository lessonRepository;
    private final AssignmentAttemptRepository attemptRepository;

    @Transactional(readOnly = true)
    public List<AssignmentDto> listAssignments(UUID lessonId) {
        requireLesson(lessonId);
        return assignmentRepository.findByLessonId(lessonId).stream().map(this::toDto).toList();
    }

    @Transactional(readOnly = true)
    public AssignmentDto getAssignment(UUID assignmentId) {
        return toDto(requireAssignment(assignmentId));
    }

    @Transactional
    public AssignmentDto createAssignment(UUID lessonId, CreateAssignmentRequest request) {
        Lesson lesson = requireOpenLesson(requireLesson(lessonId));
        Instant now = Instant.now();
        Assignment assignment = new Assignment();
        assignment.setLesson(lesson);
        assignment.setTitle(request.title().strip());
        assignment.setInstructions(request.instructions());
        assignment.setDueAt(request.dueAt());
        assignment.setMaxAttempts(request.maxAttempts() == null ? 1 : request.maxAttempts());
        assignment.setAttemptScoring(request.attemptScoring() == null ? "highest" : request.attemptScoring());
        assignment.setRequiredToUnlock(Boolean.TRUE.equals(request.requiredToUnlock()));
        assignment.setPassPercentage(request.passPercentage() == null ? 50 : request.passPercentage());
        assignment.setStatus(AssignmentStatus.DRAFT);
        assignment.setCreatedAt(now);
        assignment.setUpdatedAt(now);
        return toDto(assignmentRepository.save(assignment));
    }

    @Transactional
    public AssignmentDto updateAssignment(UUID assignmentId, UpdateAssignmentRequest request) {
        Assignment assignment = requireEditableAssignment(assignmentId);

        if (request.title() != null) {
            assignment.setTitle(request.title().strip());
        }
        if (request.instructions() != null) {
            assignment.setInstructions(request.instructions());
        }
        if (request.dueAt() != null) {
            assignment.setDueAt(request.dueAt());
        }
        if (request.maxAttempts() != null) {
            assignment.setMaxAttempts(request.maxAttempts());
        }
        if (request.attemptScoring() != null) {
            assignment.setAttemptScoring(request.attemptScoring());
        }
        if (request.requiredToUnlock() != null) {
            assignment.setRequiredToUnlock(request.requiredToUnlock());
        }
        if (request.passPercentage() != null) {
            assignment.setPassPercentage(request.passPercentage());
        }
        if (request.status() != null) {
            if (AssignmentStatus.PUBLISHED.equals(request.status())
                    && questionRepository.countByAssignmentId(assignmentId) == 0) {
                throw new InvalidRequestException("Add at least one question before publishing the assignment.");
            }
            if (AssignmentStatus.DRAFT.equals(request.status())
                    && !AssignmentStatus.DRAFT.equals(assignment.getStatus())) {
                requireNoAttempts(assignmentId, "unpublished");
            }
            assignment.setStatus(request.status());
        }
        assignment.setUpdatedAt(Instant.now());
        return toDto(assignmentRepository.saveAndFlush(assignment));
    }

    /** Only drafts can be deleted; unpublish a published assignment first. */
    @Transactional
    public void deleteAssignment(UUID assignmentId) {
        Assignment assignment = requireAssignment(assignmentId);
        requireNoAttempts(assignmentId, "deleted");
        if (!AssignmentStatus.DRAFT.equals(assignment.getStatus())) {
            throw new InvalidRequestException("Only draft assignments can be deleted; unpublish it first.");
        }
        assignmentRepository.delete(assignment);
    }

    @Transactional
    public QuestionDto addQuestion(UUID assignmentId, CreateQuestionRequest request) {
        Assignment assignment = requireEditableAssignment(assignmentId);
        requireNoAttempts(assignmentId, "changed");
        Instant now = Instant.now();
        Question question = new Question();
        question.setAssignment(assignment);
        question.setQuestionType(request.questionType());
        question.setPrompt(request.prompt().strip());
        question.setPoints(request.points());
        question.setSortOrder(request.sortOrder() == null ? nextSortOrder(assignmentId) : request.sortOrder());
        question.setCreatedAt(now);
        question.setUpdatedAt(now);
        applyAnswerKey(question, request.options(), request.acceptedAnswers());
        return toDto(questionRepository.save(question));
    }

    @Transactional
    public QuestionDto updateQuestion(UUID assignmentId, UUID questionId, UpdateQuestionRequest request) {
        requireEditableAssignment(assignmentId);
        requireNoAttempts(assignmentId, "changed");
        Question question = requireQuestion(assignmentId, questionId);

        if (request.prompt() != null) {
            question.setPrompt(request.prompt().strip());
        }
        if (request.points() != null) {
            question.setPoints(request.points());
        }
        if (request.sortOrder() != null) {
            question.setSortOrder(request.sortOrder());
        }
        List<QuestionOptionRequest> options = request.options() != null ? request.options() : currentOptions(question);
        List<String> accepted = request.acceptedAnswers() != null ? request.acceptedAnswers()
                : question.getAcceptedAnswers();
        applyAnswerKey(question, options, accepted);
        question.setUpdatedAt(Instant.now());
        return toDto(questionRepository.saveAndFlush(question));
    }

    @Transactional
    public void deleteQuestion(UUID assignmentId, UUID questionId) {
        Assignment assignment = requireEditableAssignment(assignmentId);
        requireNoAttempts(assignmentId, "changed");
        Question question = requireQuestion(assignmentId, questionId);
        if (AssignmentStatus.PUBLISHED.equals(assignment.getStatus())
                && questionRepository.countByAssignmentId(assignmentId) <= 1) {
            throw new InvalidRequestException(
                    "A published assignment needs at least one question; unpublish it before removing the last one.");
        }
        questionRepository.delete(question);
    }

    /** Validates the combination of type, options, and accepted answers, then writes them to the question. */
    private void applyAnswerKey(Question question, List<QuestionOptionRequest> options, List<String> accepted) {
        List<QuestionOptionRequest> opts = options == null ? List.of() : options;
        List<String> answers = accepted == null ? List.of() : accepted.stream().map(String::strip).toList();
        long correct = opts.stream().filter(QuestionOptionRequest::correct).count();

        switch (question.getQuestionType()) {
            case QuestionType.SINGLE_CHOICE -> {
                requireOptionCount(opts, MIN_OPTIONS, 10, "A single-choice question");
                if (correct != 1) {
                    throw new InvalidRequestException("A single-choice question needs exactly one correct option.");
                }
                requireNoAcceptedAnswers(answers);
            }
            case QuestionType.MULTIPLE_CHOICE -> {
                requireOptionCount(opts, MIN_OPTIONS, 10, "A multiple-choice question");
                if (correct < 1) {
                    throw new InvalidRequestException("A multiple-choice question needs at least one correct option.");
                }
                requireNoAcceptedAnswers(answers);
            }
            case QuestionType.TRUE_FALSE -> {
                requireOptionCount(opts, 2, 2, "A true/false question");
                if (correct != 1) {
                    throw new InvalidRequestException("A true/false question needs exactly one correct option.");
                }
                requireNoAcceptedAnswers(answers);
            }
            case QuestionType.SHORT_TEXT -> {
                if (!opts.isEmpty()) {
                    throw new InvalidRequestException("A short-text question cannot have options.");
                }
            }
            case QuestionType.FILE_UPLOAD, QuestionType.AUDIO_UPLOAD -> {
                if (!opts.isEmpty()) {
                    throw new InvalidRequestException("An upload question cannot have options.");
                }
                requireNoAcceptedAnswers(answers);
            }
            default -> throw new InvalidRequestException("Unsupported question type '" + question.getQuestionType() + "'.");
        }

        question.getOptions().clear();
        int order = 0;
        for (QuestionOptionRequest source : opts) {
            QuestionOption option = new QuestionOption();
            option.setQuestion(question);
            option.setOptionText(source.text().strip());
            option.setSortOrder(order++);
            option.setCorrect(source.correct());
            question.getOptions().add(option);
        }
        boolean shortText = QuestionType.SHORT_TEXT.equals(question.getQuestionType());
        question.setAcceptedAnswers(shortText && !answers.isEmpty() ? new ArrayList<>(answers) : null);
        // Choice questions are always auto-graded; short text only when there is an answer key.
        question.setAutoGraded(!QuestionType.isUpload(question.getQuestionType())
                && (!shortText || !answers.isEmpty()));
    }

    private void requireOptionCount(List<QuestionOptionRequest> options, int min, int max, String what) {
        if (options.size() < min || options.size() > max) {
            throw new InvalidRequestException(min == max
                    ? what + " needs exactly " + min + " options."
                    : what + " needs between " + min + " and " + max + " options.");
        }
    }

    private void requireNoAcceptedAnswers(List<String> answers) {
        if (!answers.isEmpty()) {
            throw new InvalidRequestException("Accepted answers apply to short-text questions only.");
        }
    }

    private List<QuestionOptionRequest> currentOptions(Question question) {
        return question.getOptions().stream()
                .map(option -> new QuestionOptionRequest(option.getOptionText(), option.isCorrect())).toList();
    }

    private int nextSortOrder(UUID assignmentId) {
        return questionRepository.findByAssignmentId(assignmentId).stream()
                .mapToInt(Question::getSortOrder).max().orElse(-1) + 1;
    }

    private void requireNoAttempts(UUID assignmentId, String action) {
        if (attemptRepository.existsByAssignmentId(assignmentId)) {
            throw new InvalidRequestException(
                    "Students have already started this assignment, so it can no longer be " + action + ".");
        }
    }

    private Lesson requireLesson(UUID lessonId) {
        return lessonRepository.findById(lessonId)
                .orElseThrow(() -> new NoSuchElementException("No lesson found with id '" + lessonId + "'"));
    }

    private Lesson requireOpenLesson(Lesson lesson) {
        if (LessonStatus.CANCELLED.equals(lesson.getStatus()) || LessonStatus.COMPLETED.equals(lesson.getStatus())) {
            throw new InvalidRequestException("A " + lesson.getStatus() + " lesson can no longer be edited.");
        }
        return lesson;
    }

    private Assignment requireAssignment(UUID assignmentId) {
        return assignmentRepository.findById(assignmentId)
                .orElseThrow(() -> new NoSuchElementException("No assignment found with id '" + assignmentId + "'"));
    }

    private Assignment requireEditableAssignment(UUID assignmentId) {
        Assignment assignment = requireAssignment(assignmentId);
        requireOpenLesson(assignment.getLesson());
        return assignment;
    }

    private Question requireQuestion(UUID assignmentId, UUID questionId) {
        return questionRepository.findByIdAndAssignmentId(questionId, assignmentId)
                .orElseThrow(() -> new NoSuchElementException(
                        "No question found with id '" + questionId + "' in assignment '" + assignmentId + "'"));
    }

    private AssignmentDto toDto(Assignment assignment) {
        List<Question> questions = questionRepository.findByAssignmentId(assignment.getId());
        BigDecimal maxScore = questions.stream().map(Question::getPoints).reduce(BigDecimal.ZERO, BigDecimal::add);
        return new AssignmentDto(assignment.getId(), assignment.getLesson().getId(), assignment.getTitle(),
                assignment.getInstructions(), assignment.getDueAt(), assignment.getMaxAttempts(),
                assignment.getAttemptScoring(), assignment.isRequiredToUnlock(), assignment.getPassPercentage(),
                assignment.getStatus(), maxScore,
                questions.stream().map(this::toDto).toList(), assignment.getVersion(), assignment.getCreatedAt(),
                assignment.getUpdatedAt());
    }

    private QuestionDto toDto(Question question) {
        return new QuestionDto(question.getId(), question.getAssignment().getId(), question.getQuestionType(),
                question.getPrompt(), question.getPoints(), question.getSortOrder(), question.isAutoGraded(),
                question.getOptions().stream().map(option -> new QuestionDto.OptionDto(option.getId(),
                        option.getOptionText(), option.getSortOrder(), option.isCorrect())).toList(),
                question.getAcceptedAnswers() == null ? List.of() : List.copyOf(question.getAcceptedAnswers()));
    }
}
