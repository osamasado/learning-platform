package com.learningplatform.backend.assignment;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Set;
import java.util.UUID;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import com.learningplatform.backend.common.InvalidRequestException;
import com.learningplatform.backend.enrollment.Enrollment;
import com.learningplatform.backend.lesson.StudentLessonService;
import com.learningplatform.backend.media.MediaAsset;
import com.learningplatform.backend.media.MediaAssetRepository;
import com.learningplatform.backend.media.MediaService;
import com.learningplatform.backend.security.User;

import lombok.RequiredArgsConstructor;

/**
 * Student side of assignments (CLAUDE.md section 6: verify ownership and active enrollment; section 9:
 * locked lessons cannot be reached through direct API calls).
 *
 * <p>Rules: an assignment is visible only when it is published and its lesson is unlocked for the
 * student. Starting an attempt needs a future due date (or none) and a free attempt under
 * {@code maxAttempts}; starting while one is open returns the open one. Saving and submitting need the
 * attempt to be open, owned by the student's current active enrollment, the lesson to be unlocked, and
 * the due date not to have passed. Student responses never contain answer keys.
 */
@Service
@RequiredArgsConstructor
public class StudentAssignmentService {

    private final AssignmentRepository assignmentRepository;
    private final QuestionRepository questionRepository;
    private final AssignmentAttemptRepository attemptRepository;
    private final AnswerRepository answerRepository;
    private final StudentLessonService studentLessonService;
    private final MediaService mediaService;
    private final AssignmentResultService resultService;
    private final MediaAssetRepository mediaAssetRepository;

    private static final Set<String> FILE_EXTENSIONS = Set.of("pdf", "png", "jpg", "jpeg");
    private static final Set<String> AUDIO_EXTENSIONS = Set.of("mp3", "wav", "ogg");

    /** Result of {@link #startAttempt}: {@code created} is false when an open attempt was returned. */
    public record StartResult(boolean created, AttemptDto attempt) {
    }

    @Transactional(readOnly = true)
    public List<StudentAssignmentDto> listAssignments(User student, UUID lessonId) {
        Enrollment enrollment = studentLessonService.requireUnlockedLessonEnrollment(student, lessonId);
        return assignmentRepository.findByLessonId(lessonId).stream()
                .filter(a -> AssignmentStatus.PUBLISHED.equals(a.getStatus()))
                .map(a -> toDto(a, enrollment))
                .toList();
    }

    @Transactional(readOnly = true)
    public StudentAssignmentDto getAssignment(User student, UUID assignmentId) {
        Assignment assignment = requirePublishedAssignment(assignmentId);
        Enrollment enrollment = studentLessonService.requireUnlockedLessonEnrollment(student,
                assignment.getLesson().getId());
        return toDto(assignment, enrollment);
    }

    /** The student's own attempts at an assignment, oldest first; this is how past results and feedback are read. */
    @Transactional(readOnly = true)
    public List<AttemptDto> listAttempts(User student, UUID assignmentId) {
        Assignment assignment = requirePublishedAssignment(assignmentId);
        Enrollment enrollment = studentLessonService.requireUnlockedLessonEnrollment(student,
                assignment.getLesson().getId());
        return attemptRepository.findByAssignmentAndEnrollment(assignmentId, enrollment.getId()).stream()
                .map(this::toDto).toList();
    }

    @Transactional
    public StartResult startAttempt(User student, UUID assignmentId) {
        Assignment assignment = requirePublishedAssignment(assignmentId);
        Enrollment enrollment = studentLessonService.requireUnlockedLessonEnrollment(student,
                assignment.getLesson().getId());

        var open = attemptRepository.findOpenAttempt(assignmentId, enrollment.getId());
        if (open.isPresent()) {
            return new StartResult(false, toDto(open.get()));
        }
        Instant now = Instant.now();
        requireNotPastDue(assignment, now);
        long used = attemptRepository.countByAssignmentAndEnrollment(assignmentId, enrollment.getId());
        if (used >= assignment.getMaxAttempts()) {
            throw new InvalidRequestException("You have used all " + assignment.getMaxAttempts()
                    + " attempt(s) for this assignment.");
        }

        AssignmentAttempt attempt = new AssignmentAttempt();
        attempt.setAssignment(assignment);
        attempt.setEnrollment(enrollment);
        attempt.setAttemptNumber(attemptRepository.maxAttemptNumber(assignmentId, enrollment.getId()) + 1);
        attempt.setStatus(AttemptStatus.IN_PROGRESS);
        attempt.setStartedAt(now);
        attempt.setCreatedAt(now);
        attempt.setUpdatedAt(now);
        try {
            attempt = attemptRepository.saveAndFlush(attempt);
        } catch (DataIntegrityViolationException e) {
            // Two simultaneous starts: the unique indexes allow only one.
            throw new InvalidRequestException("An attempt for this assignment was just started; reload and continue it.");
        }
        return new StartResult(true, toDto(attempt));
    }

    @Transactional(readOnly = true)
    public AttemptDto getAttempt(User student, UUID attemptId) {
        AssignmentAttempt attempt = requireAttempt(attemptId);
        requireOwner(student, attempt);
        return toDto(attempt);
    }

    @Transactional
    public AttemptDto saveAnswers(User student, UUID attemptId, SaveAnswersRequest request) {
        AssignmentAttempt attempt = requireWritableAttempt(student, attemptId);
        UUID assignmentId = attempt.getAssignment().getId();
        Instant now = Instant.now();

        // Validate every entry first and write only when all are valid, so a bad entry saves nothing.
        Set<UUID> seen = new HashSet<>();
        List<PreparedAnswer> prepared = new ArrayList<>();
        for (SaveAnswersRequest.AnswerInput input : request.answers()) {
            if (!seen.add(input.questionId())) {
                throw new InvalidRequestException("Question " + input.questionId() + " appears more than once.");
            }
            Question question = questionRepository.findByIdAndAssignmentId(input.questionId(), assignmentId)
                    .orElseThrow(() -> new InvalidRequestException(
                            "Question " + input.questionId() + " does not belong to this assignment."));
            prepared.add(prepare(question, input));
        }
        for (PreparedAnswer answer : prepared) {
            write(attempt, answer, now);
        }
        attempt.setUpdatedAt(now);
        attemptRepository.save(attempt);
        return toDto(attempt);
    }

    /** Replaces the file answer of an upload question; the file goes through the private media rules. */
    @Transactional
    public AttemptDto uploadFile(User student, UUID attemptId, UUID questionId, MultipartFile file) {
        AssignmentAttempt attempt = requireWritableAttempt(student, attemptId);
        Question question = requireUploadQuestion(attempt, questionId);
        Set<String> extensions = QuestionType.AUDIO_UPLOAD.equals(question.getQuestionType()) ? AUDIO_EXTENSIONS
                : FILE_EXTENSIONS;
        MediaAsset asset = mediaAssetRepository.getReferenceById(mediaService.upload(student, file, extensions).id());

        Instant now = Instant.now();
        Answer answer = answerRepository.findByAttemptIdAndQuestionId(attemptId, questionId).orElseGet(() -> {
            Answer created = new Answer();
            created.setAttempt(attempt);
            created.setQuestion(question);
            created.setCreatedAt(now);
            return created;
        });
        answer.setMediaAsset(asset); // a replaced file stays in storage, unreferenced and unreachable
        answer.setUpdatedAt(now);
        answerRepository.saveAndFlush(answer);
        attempt.setUpdatedAt(now);
        attemptRepository.save(attempt);
        return toDto(attempt);
    }

    @Transactional
    public AttemptDto removeFile(User student, UUID attemptId, UUID questionId) {
        AssignmentAttempt attempt = requireWritableAttempt(student, attemptId);
        requireUploadQuestion(attempt, questionId);
        answerRepository.findByAttemptIdAndQuestionId(attemptId, questionId).ifPresent(answerRepository::delete);
        answerRepository.flush();
        attempt.setUpdatedAt(Instant.now());
        attemptRepository.save(attempt);
        return toDto(attempt);
    }

    private Question requireUploadQuestion(AssignmentAttempt attempt, UUID questionId) {
        Question question = questionRepository.findByIdAndAssignmentId(questionId, attempt.getAssignment().getId())
                .orElseThrow(() -> new InvalidRequestException(
                        "Question " + questionId + " does not belong to this assignment."));
        if (!QuestionType.isUpload(question.getQuestionType())) {
            throw new InvalidRequestException("This question is not answered with a file.");
        }
        return question;
    }

    @Transactional
    public AttemptDto submit(User student, UUID attemptId) {
        AssignmentAttempt attempt = requireWritableAttempt(student, attemptId);
        Instant now = Instant.now();
        attempt.setStatus(AttemptStatus.SUBMITTED);
        attempt.setSubmittedAt(now);
        autoGrade(attempt, now);
        attempt.setDurationSeconds((int) Math.min(Integer.MAX_VALUE,
                Math.max(0, Duration.between(attempt.getStartedAt(), now).toSeconds())));
        attempt.setUpdatedAt(now);
        return toDto(attemptRepository.save(attempt));
    }

    /**
     * Scores every auto-graded question. Unanswered ones count as 0. Answers to questions that need a
     * teacher stay ungraded; if there are none the attempt is final (graded), otherwise it stays submitted.
     */
    private void autoGrade(AssignmentAttempt attempt, Instant now) {
        List<Question> questions = questionRepository.findByAssignmentId(attempt.getAssignment().getId());
        Map<UUID, Answer> answers = new HashMap<>();
        for (Answer answer : answerRepository.findByAttemptId(attempt.getId())) {
            answers.put(answer.getQuestion().getId(), answer);
        }
        BigDecimal total = BigDecimal.ZERO.setScale(2);
        boolean waitingForTeacher = false;
        for (Question question : questions) {
            Answer answer = answers.get(question.getId());
            if (!question.isAutoGraded()) {
                waitingForTeacher |= answer != null;
                continue;
            }
            AnswerScorer.Result result;
            if (answer == null) {
                result = AnswerScorer.unanswered();
            } else if (QuestionType.SHORT_TEXT.equals(question.getQuestionType())) {
                result = AnswerScorer.scoreShortText(question, answer.getTextResponse());
            } else {
                Set<UUID> selected = new HashSet<>();
                answer.getSelectedOptions().forEach(o -> selected.add(o.getId()));
                result = AnswerScorer.scoreChoice(question, selected);
            }
            if (answer != null) {
                answer.setCorrect(result.correct());
                answer.setScore(result.score());
                answer.setUpdatedAt(now);
                answerRepository.save(answer);
            }
            total = total.add(result.score());
        }
        attempt.setScore(total);
        if (!waitingForTeacher) {
            attempt.setStatus(AttemptStatus.GRADED);
            attempt.setGradedAt(now);
        }
    }

    private record PreparedAnswer(Question question, Set<QuestionOption> options, String text) {
    }

    private PreparedAnswer prepare(Question question, SaveAnswersRequest.AnswerInput input) {
        if (QuestionType.isUpload(question.getQuestionType())) {
            throw new InvalidRequestException("Answer this question by uploading a file, not with this request.");
        }
        List<UUID> selected = input.selectedOptionIds() == null ? List.of() : input.selectedOptionIds();
        String text = input.textResponse() == null ? "" : input.textResponse().strip();
        boolean shortText = QuestionType.SHORT_TEXT.equals(question.getQuestionType());

        if (shortText && !selected.isEmpty()) {
            throw new InvalidRequestException("A short-text question is answered with text, not options.");
        }
        if (!shortText && !text.isEmpty()) {
            throw new InvalidRequestException("A choice question is answered with options, not text.");
        }
        if (new HashSet<>(selected).size() != selected.size()) {
            throw new InvalidRequestException("An option was selected more than once.");
        }
        boolean singleOnly = QuestionType.SINGLE_CHOICE.equals(question.getQuestionType())
                || QuestionType.TRUE_FALSE.equals(question.getQuestionType());
        if (singleOnly && selected.size() > 1) {
            throw new InvalidRequestException("Select only one option for this question.");
        }
        Set<QuestionOption> options = new HashSet<>();
        for (UUID optionId : selected) {
            options.add(question.getOptions().stream().filter(o -> o.getId().equals(optionId)).findFirst()
                    .orElseThrow(() -> new InvalidRequestException(
                            "Option " + optionId + " does not belong to question " + question.getId() + ".")));
        }

        return new PreparedAnswer(question, options, shortText ? text : "");
    }

    private void write(AssignmentAttempt attempt, PreparedAnswer prepared, Instant now) {
        Question question = prepared.question();
        var existing = answerRepository.findByAttemptIdAndQuestionId(attempt.getId(), question.getId());
        if (prepared.options().isEmpty() && prepared.text().isEmpty()) {
            existing.ifPresent(answerRepository::delete); // an empty answer clears the stored one
            return;
        }
        Answer answer = existing.orElseGet(() -> {
            Answer created = new Answer();
            created.setAttempt(attempt);
            created.setQuestion(question);
            created.setCreatedAt(now);
            return created;
        });
        answer.setSelectedOptions(prepared.options());
        answer.setTextResponse(prepared.text().isEmpty() ? null : prepared.text());
        answer.setUpdatedAt(now);
        answerRepository.save(answer);
    }

    /** An open attempt of the student's current enrollment, with the lesson still unlocked and the due date ahead. */
    private AssignmentAttempt requireWritableAttempt(User student, UUID attemptId) {
        AssignmentAttempt attempt = requireAttempt(attemptId);
        Assignment assignment = attempt.getAssignment();
        Enrollment enrollment = studentLessonService.requireUnlockedLessonEnrollment(student,
                assignment.getLesson().getId());
        if (!enrollment.getId().equals(attempt.getEnrollment().getId())) {
            throw new AccessDeniedException("This attempt does not belong to you.");
        }
        if (!AttemptStatus.IN_PROGRESS.equals(attempt.getStatus())) {
            throw new InvalidRequestException("This attempt has already been submitted.");
        }
        if (!AssignmentStatus.PUBLISHED.equals(assignment.getStatus())) {
            throw new InvalidRequestException("This assignment is no longer available.");
        }
        requireNotPastDue(assignment, Instant.now());
        return attempt;
    }

    private void requireOwner(User student, AssignmentAttempt attempt) {
        UUID courseId = attempt.getAssignment().getLesson().getCourse().getId();
        Enrollment enrollment = studentLessonService.requireActiveEnrollment(student, courseId);
        if (!enrollment.getId().equals(attempt.getEnrollment().getId())) {
            throw new AccessDeniedException("This attempt does not belong to you.");
        }
    }

    private void requireNotPastDue(Assignment assignment, Instant now) {
        if (assignment.getDueAt() != null && !now.isBefore(assignment.getDueAt())) {
            throw new InvalidRequestException("The due date for this assignment has passed.");
        }
    }

    private AssignmentAttempt requireAttempt(UUID attemptId) {
        return attemptRepository.findById(attemptId)
                .orElseThrow(() -> new NoSuchElementException("No attempt found with id '" + attemptId + "'"));
    }

    /** A draft assignment is indistinguishable from one that does not exist. */
    private Assignment requirePublishedAssignment(UUID assignmentId) {
        return assignmentRepository.findById(assignmentId)
                .filter(a -> AssignmentStatus.PUBLISHED.equals(a.getStatus()))
                .orElseThrow(() -> new NoSuchElementException("No assignment found with id '" + assignmentId + "'"));
    }

    private StudentAssignmentDto toDto(Assignment assignment, Enrollment enrollment) {
        List<Question> questions = questionRepository.findByAssignmentId(assignment.getId());
        BigDecimal maxScore = questions.stream().map(Question::getPoints).reduce(BigDecimal.ZERO, BigDecimal::add);
        List<StudentAssignmentDto.Question> studentQuestions = questions.stream()
                .map(q -> new StudentAssignmentDto.Question(q.getId(), q.getQuestionType(), q.getPrompt(),
                        q.getPoints(), q.getSortOrder(),
                        q.getOptions().stream()
                                .map(o -> new StudentAssignmentDto.Option(o.getId(), o.getOptionText(),
                                        o.getSortOrder()))
                                .toList()))
                .toList();
        return new StudentAssignmentDto(assignment.getId(), assignment.getLesson().getId(), assignment.getTitle(),
                assignment.getInstructions(), assignment.getDueAt(), assignment.getMaxAttempts(),
                attemptRepository.countByAssignmentAndEnrollment(assignment.getId(), enrollment.getId()),
                assignment.isRequiredToUnlock(), maxScore, assignment.getPassPercentage(),
                resultService.resultScore(assignment, enrollment.getId()),
                resultService.passed(assignment, enrollment.getId()), studentQuestions);
    }

    private AttemptDto toDto(AssignmentAttempt attempt) {
        // Results are shown only once the whole attempt is graded.
        boolean graded = AttemptStatus.GRADED.equals(attempt.getStatus());
        List<AttemptDto.AnswerDto> answers = answerRepository.findByAttemptId(attempt.getId()).stream()
                .map(a -> new AttemptDto.AnswerDto(a.getQuestion().getId(),
                        a.getSelectedOptions().stream().map(QuestionOption::getId).sorted().toList(),
                        a.getTextResponse(), a.getMediaAsset() == null ? null : a.getMediaAsset().getId(),
                        a.getMediaAsset() == null ? null : a.getMediaAsset().getOriginalFilename(),
                        graded ? a.getCorrect() : null, graded ? a.getScore() : null,
                        graded ? a.getFeedback() : null))
                .toList();
        BigDecimal maxScore = graded ? questionRepository.findByAssignmentId(attempt.getAssignment().getId())
                .stream().map(Question::getPoints).reduce(BigDecimal.ZERO, BigDecimal::add) : null;
        return new AttemptDto(attempt.getId(), attempt.getAssignment().getId(), attempt.getAttemptNumber(),
                attempt.getStatus(), attempt.getStartedAt(), attempt.getSubmittedAt(), attempt.getDurationSeconds(),
                graded ? attempt.getScore() : null, maxScore, graded ? attempt.getFeedback() : null, answers);
    }
}
