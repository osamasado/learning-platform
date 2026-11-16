package com.learningplatform.backend.assignment;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

import com.jayway.jsonpath.JsonPath;
import com.learningplatform.backend.TestcontainersConfiguration;
import com.learningplatform.backend.course.Course;
import com.learningplatform.backend.course.CourseRepository;
import com.learningplatform.backend.course.CourseTeacher;
import com.learningplatform.backend.course.CourseTeacherRepository;
import com.learningplatform.backend.enrollment.Enrollment;
import com.learningplatform.backend.enrollment.EnrollmentRepository;
import com.learningplatform.backend.enrollment.EnrollmentStatus;
import com.learningplatform.backend.lesson.Lesson;
import com.learningplatform.backend.lesson.LessonRepository;
import com.learningplatform.backend.lesson.LessonStatus;
import com.learningplatform.backend.security.Role;
import com.learningplatform.backend.security.TestUsers;
import com.learningplatform.backend.security.User;
import com.learningplatform.backend.security.UserRepository;
import com.learningplatform.backend.security.UserStatus;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
@Transactional
class StudentAssignmentControllerTest {

    /** An assignment with one question of each type; ids are filled in from the saved entities. */
    private record Fixture(Assignment assignment, Question single, Question multiple, Question trueFalse,
            Question shortText) {
        UUID option(Question question, String text) {
            return question.getOptions().stream().filter(o -> o.getOptionText().equals(text)).findFirst()
                    .orElseThrow().getId();
        }
    }

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private CourseRepository courseRepository;

    @Autowired
    private CourseTeacherRepository courseTeacherRepository;

    @Autowired
    private EnrollmentRepository enrollmentRepository;

    @Autowired
    private LessonRepository lessonRepository;

    @Autowired
    private AssignmentRepository assignmentRepository;

    @Autowired
    private QuestionRepository questionRepository;

    @Autowired
    private AssignmentAttemptRepository attemptRepository;

    @Autowired
    private AnswerRepository answerRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private MockHttpSession login(String email, String role) throws Exception {
        userRepository.save(TestUsers.build(email, passwordEncoder.encode("correct-password"), role,
                UserStatus.ACTIVE));
        MvcResult result = mockMvc.perform(post("/api/v1/auth/login")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"%s","password":"correct-password"}
                                """.formatted(email)))
                .andExpect(status().isNoContent())
                .andReturn();
        return (MockHttpSession) result.getRequest().getSession(false);
    }

    private Course persistCourse(String slug) {
        Course course = new Course();
        course.setSlug(slug);
        course.setStatus("published");
        course.setLevel("Beginner");
        course.setLanguage("en");
        course.setDurationWeeks(4);
        course.setSyllabusHighlights(List.of());
        course.setCreatedAt(Instant.now());
        course.setUpdatedAt(Instant.now());
        return courseRepository.save(course);
    }

    private void enroll(String studentEmail, Course course, String status) {
        User student = userRepository.findByEmail(studentEmail).orElseThrow();
        Enrollment enrollment = new Enrollment();
        enrollment.setCourse(course);
        enrollment.setStudent(student);
        enrollment.setStatus(status);
        enrollment.setEnrolledAt(Instant.now());
        enrollment.setCreatedAt(Instant.now());
        enrollment.setUpdatedAt(Instant.now());
        enrollmentRepository.save(enrollment);
    }

    private Lesson persistLesson(Course course, int sequence, String lessonStatus, String mode) {
        Lesson lesson = new Lesson();
        lesson.setCourse(course);
        lesson.setTitle("Lesson " + sequence);
        lesson.setSequenceNumber(sequence);
        lesson.setStatus(lessonStatus);
        lesson.setAvailabilityMode(mode);
        lesson.setCreatedAt(Instant.now());
        lesson.setUpdatedAt(Instant.now());
        return lessonRepository.save(lesson);
    }

    private Fixture persistAssignment(Lesson lesson, String status, int maxAttempts, Instant dueAt) {
        Assignment assignment = new Assignment();
        assignment.setLesson(lesson);
        assignment.setTitle("Greetings quiz");
        assignment.setInstructions("Answer everything");
        assignment.setDueAt(dueAt);
        assignment.setMaxAttempts(maxAttempts);
        assignment.setAttemptScoring("highest");
        assignment.setStatus(status);
        assignment.setCreatedAt(Instant.now());
        assignment.setUpdatedAt(Instant.now());
        assignment = assignmentRepository.save(assignment);
        Question single = persistQuestion(assignment, QuestionType.SINGLE_CHOICE, "Capital of Germany?", 0,
                new String[] {"Berlin", "Paris"}, 0);
        Question multiple = persistQuestion(assignment, QuestionType.MULTIPLE_CHOICE, "Pick greetings", 1,
                new String[] {"Hallo", "Tschuess", "Guten Tag"}, 0, 2);
        Question trueFalse = persistQuestion(assignment, QuestionType.TRUE_FALSE, "Berlin is in Germany", 2,
                new String[] {"True", "False"}, 0);
        Question shortText = persistQuestion(assignment, QuestionType.SHORT_TEXT, "Say hello", 3, new String[0]);
        shortText.setAcceptedAnswers(List.of("Hallo"));
        questionRepository.save(shortText);
        return new Fixture(assignment, single, multiple, trueFalse, shortText);
    }

    private Question persistQuestion(Assignment assignment, String type, String prompt, int order,
            String[] optionTexts, int... correctIndexes) {
        Question question = new Question();
        question.setAssignment(assignment);
        question.setQuestionType(type);
        question.setPrompt(prompt);
        question.setPoints(new BigDecimal("2.00"));
        question.setSortOrder(order);
        question.setAutoGraded(true);
        question.setCreatedAt(Instant.now());
        question.setUpdatedAt(Instant.now());
        for (int i = 0; i < optionTexts.length; i++) {
            QuestionOption option = new QuestionOption();
            option.setQuestion(question);
            option.setOptionText(optionTexts[i]);
            option.setSortOrder(i);
            for (int correct : correctIndexes) {
                option.setCorrect(option.isCorrect() || correct == i);
            }
            question.getOptions().add(option);
        }
        return questionRepository.saveAndFlush(question);
    }

    private String send(MockHttpSession session, MockHttpServletRequestBuilder builder, String body, int expected)
            throws Exception {
        MockHttpServletRequestBuilder request = builder.with(csrf()).session(session);
        if (body != null) {
            request = request.contentType(MediaType.APPLICATION_JSON).content(body);
        }
        return mockMvc.perform(request).andExpect(status().is(expected)).andReturn().getResponse()
                .getContentAsString();
    }

    private String startAttempt(MockHttpSession student, Assignment assignment, int expected) throws Exception {
        return send(student, post("/api/v1/student/assignments/" + assignment.getId() + "/attempts"), null,
                expected);
    }

    private String attemptId(String attemptJson) {
        return JsonPath.read(attemptJson, "$.id");
    }

    private String answersJson(String... entries) {
        return "{\"answers\":[" + String.join(",", entries) + "]}";
    }

    private String choice(Question question, UUID... options) {
        String ids = String.join(",", java.util.Arrays.stream(options).map(id -> "\"" + id + "\"").toList());
        return "{\"questionId\":\"" + question.getId() + "\",\"selectedOptionIds\":[" + ids + "]}";
    }

    private String text(Question question, String text) {
        return "{\"questionId\":\"" + question.getId() + "\",\"textResponse\":\"" + text + "\"}";
    }

    @Test
    void studentSeesOnlyPublishedAssignmentsOfAnUnlockedLessonWithoutAnswerKeys() throws Exception {
        MockHttpSession student = login("att-view@example.com", Role.STUDENT);
        Course course = persistCourse("att-view");
        enroll("att-view@example.com", course, EnrollmentStatus.ACTIVE);
        Lesson lesson = persistLesson(course, 1, LessonStatus.PUBLISHED, "always");
        Fixture published = persistAssignment(lesson, AssignmentStatus.PUBLISHED, 2, null);
        Fixture draft = persistAssignment(lesson, AssignmentStatus.DRAFT, 1, null);

        mockMvc.perform(get("/api/v1/student/lessons/" + lesson.getId() + "/assignments").session(student))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id").value(published.assignment().getId().toString()))
                .andExpect(jsonPath("$[0].maxAttempts").value(2))
                .andExpect(jsonPath("$[0].attemptsUsed").value(0))
                .andExpect(jsonPath("$[0].maxScore").value(8.0))
                .andExpect(jsonPath("$[0].questions", hasSize(4)))
                .andExpect(jsonPath("$[0].questions[0].options[0].text").value("Berlin"))
                .andExpect(jsonPath("$[0].questions[0].options[0].correct").doesNotExist())
                .andExpect(jsonPath("$[0].questions[3].acceptedAnswers").doesNotExist());
        mockMvc.perform(get("/api/v1/student/assignments/" + published.assignment().getId()).session(student))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.questions[1].options[0].correct").doesNotExist());
        mockMvc.perform(get("/api/v1/student/assignments/" + draft.assignment().getId()).session(student))
                .andExpect(status().isNotFound());
        send(student, post("/api/v1/student/assignments/" + draft.assignment().getId() + "/attempts"), null, 404);
    }

    @Test
    void anAttemptCanBeStartedAnsweredReplacedClearedAndSubmitted() throws Exception {
        MockHttpSession student = login("att-flow@example.com", Role.STUDENT);
        Course course = persistCourse("att-flow");
        enroll("att-flow@example.com", course, EnrollmentStatus.ACTIVE);
        Lesson lesson = persistLesson(course, 1, LessonStatus.PUBLISHED, "always");
        Fixture f = persistAssignment(lesson, AssignmentStatus.PUBLISHED, 1, Instant.now().plus(Duration.ofDays(1)));

        String started = startAttempt(student, f.assignment(), 201);
        String attemptId = attemptId(started);
        assertThat((Integer) JsonPath.read(started, "$.attemptNumber")).isEqualTo(1);
        assertThat((String) JsonPath.read(started, "$.status")).isEqualTo("in_progress");
        // Starting again resumes the open attempt instead of creating another.
        assertThat(attemptId(startAttempt(student, f.assignment(), 200))).isEqualTo(attemptId);
        assertThat(attemptRepository.count()).isEqualTo(1);

        String url = "/api/v1/student/attempts/" + attemptId;
        send(student, put(url + "/answers"), answersJson(
                choice(f.single(), f.option(f.single(), "Paris")),
                choice(f.multiple(), f.option(f.multiple(), "Hallo"), f.option(f.multiple(), "Guten Tag")),
                choice(f.trueFalse(), f.option(f.trueFalse(), "True")),
                text(f.shortText(), "  Hallo  ")), 200);
        // Replace one answer and clear another.
        send(student, put(url + "/answers"), answersJson(
                choice(f.single(), f.option(f.single(), "Berlin")),
                choice(f.trueFalse())), 200);

        mockMvc.perform(get(url).session(student))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.answers", hasSize(3)))
                .andExpect(jsonPath("$.answers[0].questionId").value(f.single().getId().toString()))
                .andExpect(jsonPath("$.answers[0].selectedOptionIds[0]")
                        .value(f.option(f.single(), "Berlin").toString()))
                .andExpect(jsonPath("$.answers[1].selectedOptionIds", hasSize(2)))
                .andExpect(jsonPath("$.answers[2].textResponse").value("Hallo"));

        String submitted = send(student, post(url + "/submit"), null, 200);
        assertThat((String) JsonPath.read(submitted, "$.status")).isEqualTo("graded");
        assertThat((Object) JsonPath.read(submitted, "$.submittedAt")).isNotNull();
        assertThat((Integer) JsonPath.read(submitted, "$.durationSeconds")).isGreaterThanOrEqualTo(0);

        // A submitted attempt is final.
        send(student, put(url + "/answers"), answersJson(choice(f.single(), f.option(f.single(), "Paris"))), 400);
        send(student, post(url + "/submit"), null, 400);
        mockMvc.perform(get(url).session(student))
                .andExpect(jsonPath("$.answers[0].selectedOptionIds[0]")
                        .value(f.option(f.single(), "Berlin").toString()));
        mockMvc.perform(get("/api/v1/student/assignments/" + f.assignment().getId()).session(student))
                .andExpect(jsonPath("$.attemptsUsed").value(1));
    }

    private String submitWith(MockHttpSession student, Fixture f, String... answerEntries) throws Exception {
        String attemptId = attemptId(startAttempt(student, f.assignment(), 201));
        String url = "/api/v1/student/attempts/" + attemptId;
        if (answerEntries.length > 0) {
            send(student, put(url + "/answers"), answersJson(answerEntries), 200);
        }
        send(student, post(url + "/submit"), null, 200);
        return url;
    }

    private String[] perfectAnswers(Fixture f) {
        return new String[] {
                choice(f.single(), f.option(f.single(), "Berlin")),
                choice(f.multiple(), f.option(f.multiple(), "Hallo"), f.option(f.multiple(), "Guten Tag")),
                choice(f.trueFalse(), f.option(f.trueFalse(), "True")),
                text(f.shortText(), "Hallo")};
    }

    @Test
    void submittingAutoGradesEveryQuestionTypeWithPartialCreditAndStoresTheResult() throws Exception {
        MockHttpSession student = login("grade-mixed@example.com", Role.STUDENT);
        Course course = persistCourse("grade-mixed");
        enroll("grade-mixed@example.com", course, EnrollmentStatus.ACTIVE);
        Fixture f = persistAssignment(persistLesson(course, 1, LessonStatus.PUBLISHED, "always"),
                AssignmentStatus.PUBLISHED, 1, null);

        // right, 2 of 2 correct plus 1 wrong (half credit), wrong, right with odd spacing and case
        String url = submitWith(student, f,
                choice(f.single(), f.option(f.single(), "Berlin")),
                choice(f.multiple(), f.option(f.multiple(), "Hallo"), f.option(f.multiple(), "Guten Tag"),
                        f.option(f.multiple(), "Tschuess")),
                choice(f.trueFalse(), f.option(f.trueFalse(), "False")),
                text(f.shortText(), "  hAlLo "));

        mockMvc.perform(get(url).session(student))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("graded"))
                .andExpect(jsonPath("$.score").value(5.0))
                .andExpect(jsonPath("$.maxScore").value(8.0))
                .andExpect(jsonPath("$.answers[0].correct").value(true))
                .andExpect(jsonPath("$.answers[0].score").value(2.0))
                .andExpect(jsonPath("$.answers[1].correct").value(false))
                .andExpect(jsonPath("$.answers[1].score").value(1.0))
                .andExpect(jsonPath("$.answers[2].correct").value(false))
                .andExpect(jsonPath("$.answers[2].score").value(0.0))
                .andExpect(jsonPath("$.answers[3].correct").value(true))
                .andExpect(jsonPath("$.answers[3].score").value(2.0));
        AssignmentAttempt stored = attemptRepository.findAll().get(0);
        assertThat(stored.getScore()).isEqualByComparingTo("5");
        assertThat(stored.getGradedAt()).isNotNull();
    }

    @Test
    void unansweredQuestionsScoreZeroAndAPerfectAttemptScoresEverything() throws Exception {
        MockHttpSession student = login("grade-edges@example.com", Role.STUDENT);
        Course course = persistCourse("grade-edges");
        enroll("grade-edges@example.com", course, EnrollmentStatus.ACTIVE);
        Fixture f = persistAssignment(persistLesson(course, 1, LessonStatus.PUBLISHED, "always"),
                AssignmentStatus.PUBLISHED, 2, null);

        String empty = submitWith(student, f);
        mockMvc.perform(get(empty).session(student))
                .andExpect(jsonPath("$.status").value("graded"))
                .andExpect(jsonPath("$.score").value(0.0))
                .andExpect(jsonPath("$.maxScore").value(8.0))
                .andExpect(jsonPath("$.answers", hasSize(0)));

        String perfect = submitWith(student, f, perfectAnswers(f));
        mockMvc.perform(get(perfect).session(student))
                .andExpect(jsonPath("$.score").value(8.0))
                .andExpect(jsonPath("$.answers[2].correct").value(true));
    }

    @Test
    void resultsAndCorrectnessStayHiddenWhileTheAttemptIsOpen() throws Exception {
        MockHttpSession student = login("grade-hidden@example.com", Role.STUDENT);
        Course course = persistCourse("grade-hidden");
        enroll("grade-hidden@example.com", course, EnrollmentStatus.ACTIVE);
        Fixture f = persistAssignment(persistLesson(course, 1, LessonStatus.PUBLISHED, "always"),
                AssignmentStatus.PUBLISHED, 1, null);
        String attemptId = attemptId(startAttempt(student, f.assignment(), 201));
        String url = "/api/v1/student/attempts/" + attemptId;
        send(student, put(url + "/answers"), answersJson(perfectAnswers(f)), 200);

        mockMvc.perform(get(url).session(student))
                .andExpect(jsonPath("$.status").value("in_progress"))
                .andExpect(jsonPath("$.score").value(org.hamcrest.Matchers.nullValue()))
                .andExpect(jsonPath("$.maxScore").value(org.hamcrest.Matchers.nullValue()))
                .andExpect(jsonPath("$.answers[0].correct").value(org.hamcrest.Matchers.nullValue()))
                .andExpect(jsonPath("$.answers[0].score").value(org.hamcrest.Matchers.nullValue()));
        // Nothing is graded before submission, and the answer key is never part of any response.
        assertThat(attemptRepository.findAll().get(0).getScore()).isNull();
        mockMvc.perform(get("/api/v1/student/assignments/" + f.assignment().getId()).session(student))
                .andExpect(jsonPath("$.score").value(org.hamcrest.Matchers.nullValue()))
                .andExpect(jsonPath("$.questions[3].acceptedAnswers").doesNotExist())
                .andExpect(jsonPath("$.questions[0].options[0].correct").doesNotExist());
    }

    @Test
    void aQuestionThatNeedsATeacherKeepsTheAttemptSubmittedAndHidesTheResult() throws Exception {
        MockHttpSession student = login("grade-manual@example.com", Role.STUDENT);
        Course course = persistCourse("grade-manual");
        enroll("grade-manual@example.com", course, EnrollmentStatus.ACTIVE);
        Fixture f = persistAssignment(persistLesson(course, 1, LessonStatus.PUBLISHED, "always"),
                AssignmentStatus.PUBLISHED, 3, null);
        Question essay = persistQuestion(f.assignment(), QuestionType.SHORT_TEXT, "Describe your day", 4,
                new String[0]);
        essay.setAutoGraded(false);
        questionRepository.saveAndFlush(essay);

        // Answered: the teacher has to grade it, so the attempt is not final and shows no result.
        String waiting = submitWith(student, f, choice(f.single(), f.option(f.single(), "Berlin")),
                text(essay, "I went to school."));
        mockMvc.perform(get(waiting).session(student))
                .andExpect(jsonPath("$.status").value("submitted"))
                .andExpect(jsonPath("$.score").value(org.hamcrest.Matchers.nullValue()))
                .andExpect(jsonPath("$.answers[0].correct").value(org.hamcrest.Matchers.nullValue()));
        AssignmentAttempt stored = attemptRepository.findAll().get(0);
        assertThat(stored.getScore()).isEqualByComparingTo("2"); // the auto-graded part so far
        assertThat(stored.getGradedAt()).isNull();
        Answer essayAnswer = answerRepository.findByAttemptId(stored.getId()).stream()
                .filter(a -> a.getQuestion().getId().equals(essay.getId())).findFirst().orElseThrow();
        assertThat(essayAnswer.getCorrect()).isNull();
        assertThat(essayAnswer.getScore()).isNull();

        // Leaving the manual question unanswered means there is nothing for a teacher to grade.
        String done = submitWith(student, f, choice(f.single(), f.option(f.single(), "Berlin")));
        mockMvc.perform(get(done).session(student))
                .andExpect(jsonPath("$.status").value("graded"))
                .andExpect(jsonPath("$.score").value(2.0));
    }

    @Test
    void theAssignmentScoreFollowsTheScoringPolicyOverGradedAttempts() throws Exception {
        MockHttpSession student = login("grade-policy@example.com", Role.STUDENT);
        Course course = persistCourse("grade-policy");
        enroll("grade-policy@example.com", course, EnrollmentStatus.ACTIVE);
        Fixture f = persistAssignment(persistLesson(course, 1, LessonStatus.PUBLISHED, "always"),
                AssignmentStatus.PUBLISHED, 3, null);
        String assignmentUrl = "/api/v1/student/assignments/" + f.assignment().getId();

        submitWith(student, f, perfectAnswers(f)); // 8
        submitWith(student, f); // 0

        mockMvc.perform(get(assignmentUrl).session(student))
                .andExpect(jsonPath("$.attemptsUsed").value(2))
                .andExpect(jsonPath("$.score").value(8.0)); // highest

        f.assignment().setAttemptScoring("latest");
        assignmentRepository.saveAndFlush(f.assignment());
        mockMvc.perform(get(assignmentUrl).session(student))
                .andExpect(jsonPath("$.score").value(0.0)); // latest
    }

    @Test
    void aStudentListsOwnAttemptsOldestFirstAndOthersCannot() throws Exception {
        MockHttpSession student = login("att-list@example.com", Role.STUDENT);
        MockHttpSession other = login("att-list-other@example.com", Role.STUDENT);
        Course course = persistCourse("att-list");
        enroll("att-list@example.com", course, EnrollmentStatus.ACTIVE);
        Fixture f = persistAssignment(persistLesson(course, 1, LessonStatus.PUBLISHED, "always"),
                AssignmentStatus.PUBLISHED, 3, null);
        String url = "/api/v1/student/assignments/" + f.assignment().getId() + "/attempts";

        mockMvc.perform(get(url).session(student)).andExpect(status().isOk()).andExpect(jsonPath("$", hasSize(0)));

        submitWith(student, f, perfectAnswers(f));
        startAttempt(student, f.assignment(), 201); // second attempt stays open

        mockMvc.perform(get(url).session(student))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].attemptNumber").value(1))
                .andExpect(jsonPath("$[0].status").value("graded"))
                .andExpect(jsonPath("$[0].score").value(8.0))
                .andExpect(jsonPath("$[1].attemptNumber").value(2))
                .andExpect(jsonPath("$[1].status").value("in_progress"))
                .andExpect(jsonPath("$[1].score").doesNotExist());
        mockMvc.perform(get(url).session(other)).andExpect(status().isForbidden());
        mockMvc.perform(get(url)).andExpect(status().isUnauthorized());
    }

    @Test
    void theAttemptLimitIsEnforcedAcrossSubmittedAttempts() throws Exception {
        MockHttpSession student = login("att-limit@example.com", Role.STUDENT);
        Course course = persistCourse("att-limit");
        enroll("att-limit@example.com", course, EnrollmentStatus.ACTIVE);
        Fixture f = persistAssignment(persistLesson(course, 1, LessonStatus.PUBLISHED, "always"),
                AssignmentStatus.PUBLISHED, 2, null);

        String first = attemptId(startAttempt(student, f.assignment(), 201));
        send(student, post("/api/v1/student/attempts/" + first + "/submit"), null, 200);
        String secondJson = startAttempt(student, f.assignment(), 201);
        assertThat((Integer) JsonPath.read(secondJson, "$.attemptNumber")).isEqualTo(2);
        send(student, post("/api/v1/student/attempts/" + attemptId(secondJson) + "/submit"), null, 200);

        startAttempt(student, f.assignment(), 400);
        assertThat(attemptRepository.count()).isEqualTo(2);
    }

    @Test
    void theDueDateBlocksStartingSavingAndSubmitting() throws Exception {
        MockHttpSession student = login("att-due@example.com", Role.STUDENT);
        Course course = persistCourse("att-due");
        enroll("att-due@example.com", course, EnrollmentStatus.ACTIVE);
        Fixture pastDue = persistAssignment(persistLesson(course, 1, LessonStatus.PUBLISHED, "always"),
                AssignmentStatus.PUBLISHED, 3, Instant.now().minusSeconds(60));
        Fixture later = persistAssignment(persistLesson(course, 2, LessonStatus.PUBLISHED, "always"),
                AssignmentStatus.PUBLISHED, 3, Instant.now().plus(Duration.ofHours(1)));

        startAttempt(student, pastDue.assignment(), 400);

        String attemptId = attemptId(startAttempt(student, later.assignment(), 201));
        later.assignment().setDueAt(Instant.now().minusSeconds(1)); // the deadline passes mid-attempt
        assignmentRepository.saveAndFlush(later.assignment());
        send(student, put("/api/v1/student/attempts/" + attemptId + "/answers"),
                answersJson(choice(later.single(), later.option(later.single(), "Berlin"))), 400);
        send(student, post("/api/v1/student/attempts/" + attemptId + "/submit"), null, 400);
    }

    @Test
    void invalidAnswersAreRejectedAndNothingIsSaved() throws Exception {
        MockHttpSession student = login("att-invalid@example.com", Role.STUDENT);
        Course course = persistCourse("att-invalid");
        enroll("att-invalid@example.com", course, EnrollmentStatus.ACTIVE);
        Lesson lesson = persistLesson(course, 1, LessonStatus.PUBLISHED, "always");
        Fixture f = persistAssignment(lesson, AssignmentStatus.PUBLISHED, 1, null);
        Fixture other = persistAssignment(lesson, AssignmentStatus.PUBLISHED, 1, null);
        String url = "/api/v1/student/attempts/" + attemptId(startAttempt(student, f.assignment(), 201)) + "/answers";

        // two options on a single-choice question
        send(student, put(url), answersJson(choice(f.single(), f.option(f.single(), "Berlin"),
                f.option(f.single(), "Paris"))), 400);
        // an option of another question
        send(student, put(url), answersJson(choice(f.single(), f.option(f.multiple(), "Hallo"))), 400);
        // an option of the same text but another assignment
        send(student, put(url), answersJson(choice(f.single(), other.option(other.single(), "Berlin"))), 400);
        // the same option twice
        send(student, put(url), answersJson(choice(f.multiple(), f.option(f.multiple(), "Hallo"),
                f.option(f.multiple(), "Hallo"))), 400);
        // text on a choice question, options on a short-text question
        send(student, put(url), answersJson(text(f.single(), "Berlin")), 400);
        send(student, put(url), answersJson(choice(f.shortText(), f.option(f.single(), "Berlin"))), 400);
        // a question of another assignment, and the same question twice
        send(student, put(url), answersJson(choice(other.single(), other.option(other.single(), "Berlin"))), 400);
        send(student, put(url), answersJson(text(f.shortText(), "a"), text(f.shortText(), "b")), 400);
        // bean validation: empty list
        send(student, put(url), "{\"answers\":[]}", 400);
        // one bad entry means the good one before it is not saved either
        send(student, put(url), answersJson(choice(f.single(), f.option(f.single(), "Berlin")),
                text(f.single(), "x")), 400);

        mockMvc.perform(get(url.replace("/answers", "")).session(student))
                .andExpect(jsonPath("$.answers", hasSize(0)));
    }

    @Test
    void otherStudentsAndOutsidersCannotReadChangeOrSubmitAnAttempt() throws Exception {
        MockHttpSession owner = login("att-owner@example.com", Role.STUDENT);
        MockHttpSession classmate = login("att-classmate@example.com", Role.STUDENT);
        MockHttpSession stranger = login("att-stranger@example.com", Role.STUDENT);
        MockHttpSession teacher = login("att-teacher@example.com", Role.TEACHER);
        Course course = persistCourse("att-owner");
        enroll("att-owner@example.com", course, EnrollmentStatus.ACTIVE);
        enroll("att-classmate@example.com", course, EnrollmentStatus.ACTIVE);
        Fixture f = persistAssignment(persistLesson(course, 1, LessonStatus.PUBLISHED, "always"),
                AssignmentStatus.PUBLISHED, 1, null);
        String attemptId = attemptId(startAttempt(owner, f.assignment(), 201));
        String url = "/api/v1/student/attempts/" + attemptId;
        String body = answersJson(choice(f.single(), f.option(f.single(), "Paris")));

        for (MockHttpSession denied : List.of(classmate, stranger, teacher)) {
            mockMvc.perform(get(url).session(denied)).andExpect(status().isForbidden());
            send(denied, put(url + "/answers"), body, 403);
            send(denied, post(url + "/submit"), null, 403);
        }
        // The classmate has their own, separate attempt.
        String classmateAttempt = attemptId(startAttempt(classmate, f.assignment(), 201));
        assertThat(classmateAttempt).isNotEqualTo(attemptId);

        mockMvc.perform(get("/api/v1/student/attempts/" + UUID.randomUUID()).session(owner))
                .andExpect(status().isNotFound());
        mockMvc.perform(get(url)).andExpect(status().isUnauthorized());
        mockMvc.perform(post(url + "/submit").with(csrf())).andExpect(status().isUnauthorized());
        mockMvc.perform(put(url + "/answers").session(owner).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isForbidden()); // no CSRF token
        mockMvc.perform(get(url).session(owner)).andExpect(jsonPath("$.answers", hasSize(0)));
    }

    @Test
    void lockedCancelledAndUnpaidAccessIsRefused() throws Exception {
        MockHttpSession student = login("att-locked@example.com", Role.STUDENT);
        MockHttpSession unpaid = login("att-unpaid@example.com", Role.STUDENT);
        Course course = persistCourse("att-locked");
        enroll("att-locked@example.com", course, EnrollmentStatus.ACTIVE);
        enroll("att-unpaid@example.com", course, EnrollmentStatus.PENDING_PAYMENT);
        persistLesson(course, 1, LessonStatus.PUBLISHED, "always");
        Lesson locked = persistLesson(course, 2, LessonStatus.PUBLISHED, "sequential");
        Lesson open = persistLesson(course, 3, LessonStatus.PUBLISHED, "always");
        Fixture inLocked = persistAssignment(locked, AssignmentStatus.PUBLISHED, 1, null);
        Fixture inOpen = persistAssignment(open, AssignmentStatus.PUBLISHED, 1, null);

        mockMvc.perform(get("/api/v1/student/lessons/" + locked.getId() + "/assignments").session(student))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.reason").value("previous_lesson_incomplete"));
        mockMvc.perform(get("/api/v1/student/assignments/" + inLocked.assignment().getId()).session(student))
                .andExpect(status().isForbidden());
        startAttempt(student, inLocked.assignment(), 403);
        mockMvc.perform(get("/api/v1/student/assignments/" + inOpen.assignment().getId()).session(unpaid))
                .andExpect(status().isForbidden());
        startAttempt(unpaid, inOpen.assignment(), 403);

        // A lesson cancelled while the attempt is open stops further changes.
        String attemptId = attemptId(startAttempt(student, inOpen.assignment(), 201));
        open.setStatus(LessonStatus.CANCELLED);
        lessonRepository.saveAndFlush(open);
        send(student, put("/api/v1/student/attempts/" + attemptId + "/answers"),
                answersJson(choice(inOpen.single(), inOpen.option(inOpen.single(), "Berlin"))), 403);
        send(student, post("/api/v1/student/attempts/" + attemptId + "/submit"), null, 403);
        assertThat(attemptRepository.count()).isEqualTo(1);
    }

    @Test
    void teachersCannotRestructureAnAssignmentOnceStudentsHaveStartedIt() throws Exception {
        MockHttpSession teacher = login("att-author@example.com", Role.TEACHER);
        MockHttpSession student = login("att-author-student@example.com", Role.STUDENT);
        Course course = persistCourse("att-author");
        CourseTeacher assignedTeacher = new CourseTeacher();
        assignedTeacher.setCourse(course);
        assignedTeacher.setTeacher(userRepository.findByEmail("att-author@example.com").orElseThrow());
        assignedTeacher.setCreatedAt(Instant.now());
        courseTeacherRepository.save(assignedTeacher);
        enroll("att-author-student@example.com", course, EnrollmentStatus.ACTIVE);
        Fixture f = persistAssignment(persistLesson(course, 1, LessonStatus.PUBLISHED, "always"),
                AssignmentStatus.PUBLISHED, 1, null);
        String base = "/api/v1/teacher/assignments/" + f.assignment().getId();

        // Before any attempt the structure can still change.
        send(teacher, patch(base + "/questions/" + f.shortText().getId()), "{\"points\":3}", 200);

        startAttempt(student, f.assignment(), 201);

        send(teacher, post(base + "/questions"), """
                {"questionType":"short_text","prompt":"New","points":1}
                """, 400);
        send(teacher, patch(base + "/questions/" + f.shortText().getId()), "{\"points\":5}", 400);
        mockMvc.perform(delete(base + "/questions/" + f.shortText().getId()).with(csrf()).session(teacher))
                .andExpect(status().isBadRequest());
        send(teacher, patch(base), "{\"status\":\"draft\"}", 400);
        mockMvc.perform(delete(base).with(csrf()).session(teacher)).andExpect(status().isBadRequest());
        // Wording, due date, and limits stay editable.
        send(teacher, patch(base), "{\"title\":\"Renamed\",\"maxAttempts\":3}", 200);
    }
}
