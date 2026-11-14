package com.learningplatform.backend.assignment;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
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
import com.learningplatform.backend.audit.AuditEvent;
import com.learningplatform.backend.audit.AuditEventRepository;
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
import com.learningplatform.backend.security.UserRepository;
import com.learningplatform.backend.security.UserStatus;

/** Teacher grading (issue #66): submissions list, manual and override scores, feedback, audit, access. */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
@Transactional
class TeacherGradingControllerTest {

    /** One auto-graded choice question (2 points) and two manual essays (4 and 3 points). */
    private record Fixture(Assignment assignment, Question choice, Question essayA, Question essayB,
            UUID correctOption) {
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
    private AnswerRepository answerRepository;

    @Autowired
    private AuditEventRepository auditEventRepository;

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

    private void enroll(String studentEmail, Course course) {
        Enrollment enrollment = new Enrollment();
        enrollment.setCourse(course);
        enrollment.setStudent(userRepository.findByEmail(studentEmail).orElseThrow());
        enrollment.setStatus(EnrollmentStatus.ACTIVE);
        enrollment.setEnrolledAt(Instant.now());
        enrollment.setCreatedAt(Instant.now());
        enrollment.setUpdatedAt(Instant.now());
        enrollmentRepository.save(enrollment);
    }

    private void assignTeacher(String teacherEmail, Course course) {
        CourseTeacher link = new CourseTeacher();
        link.setCourse(course);
        link.setTeacher(userRepository.findByEmail(teacherEmail).orElseThrow());
        link.setCreatedAt(Instant.now());
        courseTeacherRepository.save(link);
    }

    private Fixture persistAssignment(Course course) {
        Lesson lesson = new Lesson();
        lesson.setCourse(course);
        lesson.setTitle("Lesson 1");
        lesson.setSequenceNumber(1);
        lesson.setStatus(LessonStatus.PUBLISHED);
        lesson.setAvailabilityMode("always");
        lesson.setCreatedAt(Instant.now());
        lesson.setUpdatedAt(Instant.now());
        lesson = lessonRepository.save(lesson);

        Assignment assignment = new Assignment();
        assignment.setLesson(lesson);
        assignment.setTitle("Writing");
        assignment.setMaxAttempts(5);
        assignment.setAttemptScoring("highest");
        assignment.setStatus(AssignmentStatus.PUBLISHED);
        assignment.setCreatedAt(Instant.now());
        assignment.setUpdatedAt(Instant.now());
        assignment = assignmentRepository.save(assignment);

        Question choice = question(assignment, QuestionType.SINGLE_CHOICE, "Capital of Germany?", "2.00", 0, true);
        QuestionOption right = option(choice, "Berlin", 0, true);
        option(choice, "Paris", 1, false);
        choice = questionRepository.saveAndFlush(choice);
        Question essayA = questionRepository.saveAndFlush(
                question(assignment, QuestionType.SHORT_TEXT, "Describe your day", "4.00", 1, false));
        Question essayB = questionRepository.saveAndFlush(
                question(assignment, QuestionType.SHORT_TEXT, "Describe your family", "3.00", 2, false));
        UUID rightId = choice.getOptions().stream().filter(o -> o.getOptionText().equals(right.getOptionText()))
                .findFirst().orElseThrow().getId();
        return new Fixture(assignment, choice, essayA, essayB, rightId);
    }

    private Question question(Assignment assignment, String type, String prompt, String points, int order,
            boolean autoGraded) {
        Question question = new Question();
        question.setAssignment(assignment);
        question.setQuestionType(type);
        question.setPrompt(prompt);
        question.setPoints(new BigDecimal(points));
        question.setSortOrder(order);
        question.setAutoGraded(autoGraded);
        question.setCreatedAt(Instant.now());
        question.setUpdatedAt(Instant.now());
        return question;
    }

    private QuestionOption option(Question question, String text, int order, boolean correct) {
        QuestionOption option = new QuestionOption();
        option.setQuestion(question);
        option.setOptionText(text);
        option.setSortOrder(order);
        option.setCorrect(correct);
        question.getOptions().add(option);
        return option;
    }

    private String json(MockHttpSession session, MockHttpServletRequestBuilder builder, String body, int expected)
            throws Exception {
        MockHttpServletRequestBuilder request = builder.with(csrf()).session(session);
        if (body != null) {
            request = request.contentType(MediaType.APPLICATION_JSON).content(body);
        }
        return mockMvc.perform(request).andExpect(status().is(expected)).andReturn().getResponse()
                .getContentAsString();
    }

    /** The student answers the choice question right and both essays, then submits; returns the attempt id. */
    private String submittedAttempt(MockHttpSession student, Fixture f, boolean answerSecondEssay)
            throws Exception {
        String started = json(student, post("/api/v1/student/assignments/" + f.assignment().getId() + "/attempts"),
                null, 201);
        String attemptId = JsonPath.read(started, "$.id");
        String essayB = answerSecondEssay
                ? ",{\"questionId\":\"" + f.essayB().getId() + "\",\"textResponse\":\"I have two sisters.\"}" : "";
        json(student, put("/api/v1/student/attempts/" + attemptId + "/answers"), "{\"answers\":["
                + "{\"questionId\":\"" + f.choice().getId() + "\",\"selectedOptionIds\":[\"" + f.correctOption()
                + "\"]},"
                + "{\"questionId\":\"" + f.essayA().getId() + "\",\"textResponse\":\"I went to school.\"}"
                + essayB + "]}", 200);
        json(student, post("/api/v1/student/attempts/" + attemptId + "/submit"), null, 200);
        return attemptId;
    }

    private String grade(String questionId, String score, String feedback) {
        return "{\"questionId\":\"" + questionId + "\"" + (score == null ? "" : ",\"score\":" + score)
                + (feedback == null ? "" : ",\"feedback\":\"" + feedback + "\"") + "}";
    }

    private String gradeBody(String attemptFeedback, String... grades) {
        return "{" + (attemptFeedback == null ? "" : "\"feedback\":\"" + attemptFeedback + "\",")
                + "\"answers\":[" + String.join(",", grades) + "]}";
    }

    @Test
    void aTeacherGradesTheManualAnswersAndTheStudentThenSeesTheResultWithFeedback() throws Exception {
        MockHttpSession student = login("gr-student@example.com", Role.STUDENT);
        MockHttpSession teacher = login("gr-teacher@example.com", Role.TEACHER);
        Course course = persistCourse("gr-basic");
        enroll("gr-student@example.com", course);
        assignTeacher("gr-teacher@example.com", course);
        Fixture f = persistAssignment(course);
        String attemptId = submittedAttempt(student, f, true);
        String url = "/api/v1/teacher/attempts/" + attemptId;

        // Before grading: the student sees no result, the teacher sees the answers and the auto score so far.
        mockMvc.perform(get("/api/v1/student/attempts/" + attemptId).session(student))
                .andExpect(jsonPath("$.status").value("submitted")).andExpect(jsonPath("$.score").value(nullValue()));
        mockMvc.perform(get(url).session(teacher))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("submitted"))
                .andExpect(jsonPath("$.student.email").value("gr-student@example.com"))
                .andExpect(jsonPath("$.score").value(2.0))
                .andExpect(jsonPath("$.maxScore").value(9.0))
                .andExpect(jsonPath("$.questions", hasSize(3)))
                .andExpect(jsonPath("$.questions[0].selectedOptions[0]").value("Berlin"))
                .andExpect(jsonPath("$.questions[0].score").value(2.0))
                .andExpect(jsonPath("$.questions[1].textResponse").value("I went to school."))
                .andExpect(jsonPath("$.questions[1].score").value(nullValue()));

        MvcResult graded = mockMvc.perform(put(url + "/grade").with(csrf()).session(teacher)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(gradeBody("Good work overall", grade(f.essayA().getId().toString(), "3.5",
                                "Nice, but check the verbs"), grade(f.essayB().getId().toString(), "3", null))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("graded"))
                .andExpect(jsonPath("$.score").value(8.5))
                .andExpect(jsonPath("$.feedback").value("Good work overall"))
                .andExpect(jsonPath("$.questions[1].correct").value(false))
                .andExpect(jsonPath("$.questions[2].correct").value(true))
                .andReturn();
        UUID graderId = userRepository.findByEmail("gr-teacher@example.com").orElseThrow().getId();
        assertThat(JsonPath.<String>read(graded.getResponse().getContentAsString(), "$.graderId"))
                .isEqualTo(graderId.toString());

        mockMvc.perform(get("/api/v1/student/attempts/" + attemptId).session(student))
                .andExpect(jsonPath("$.status").value("graded"))
                .andExpect(jsonPath("$.score").value(8.5))
                .andExpect(jsonPath("$.maxScore").value(9.0))
                .andExpect(jsonPath("$.feedback").value("Good work overall"))
                .andExpect(jsonPath("$.answers[1].score").value(3.5))
                .andExpect(jsonPath("$.answers[1].feedback").value("Nice, but check the verbs"));
    }

    @Test
    void anAttemptStaysSubmittedUntilEveryAnswerHasAScoreAndGradedAttemptsCanBeAdjusted() throws Exception {
        MockHttpSession student = login("gr-part-s@example.com", Role.STUDENT);
        MockHttpSession teacher = login("gr-part-t@example.com", Role.TEACHER);
        Course course = persistCourse("gr-partial");
        enroll("gr-part-s@example.com", course);
        assignTeacher("gr-part-t@example.com", course);
        Fixture f = persistAssignment(course);
        String attemptId = submittedAttempt(student, f, true);
        String url = "/api/v1/teacher/attempts/" + attemptId + "/grade";

        json(teacher, put(url), gradeBody(null, grade(f.essayA().getId().toString(), "4", null)), 200);
        mockMvc.perform(get("/api/v1/teacher/attempts/" + attemptId).session(teacher))
                .andExpect(jsonPath("$.status").value("submitted")).andExpect(jsonPath("$.score").value(6.0))
                .andExpect(jsonPath("$.gradedAt").value(nullValue()));
        mockMvc.perform(get("/api/v1/student/attempts/" + attemptId).session(student))
                .andExpect(jsonPath("$.status").value("submitted")).andExpect(jsonPath("$.score").value(nullValue()));

        json(teacher, put(url), gradeBody(null, grade(f.essayB().getId().toString(), "1", null)), 200);
        mockMvc.perform(get("/api/v1/teacher/attempts/" + attemptId).session(teacher))
                .andExpect(jsonPath("$.status").value("graded")).andExpect(jsonPath("$.score").value(7.0));

        // Adjusting: a lower score for an essay and an override of the auto-graded answer.
        json(teacher, put(url), gradeBody("Re-checked", grade(f.essayA().getId().toString(), "2", null),
                grade(f.choice().getId().toString(), "0", "The key was wrong")), 200);
        mockMvc.perform(get("/api/v1/teacher/attempts/" + attemptId).session(teacher))
                .andExpect(jsonPath("$.status").value("graded")).andExpect(jsonPath("$.score").value(3.0))
                .andExpect(jsonPath("$.questions[0].correct").value(false))
                .andExpect(jsonPath("$.questions[0].feedback").value("The key was wrong"));

        // Every call left an audit row naming the teacher; the first full grade and the later ones differ.
        UUID teacherId = userRepository.findByEmail("gr-part-t@example.com").orElseThrow().getId();
        List<AuditEvent> events = auditEventRepository.findByEntityTypeAndEntityIdOrderByCreatedAt(
                GradingService.ENTITY_TYPE, UUID.fromString(attemptId));
        assertThat(events).extracting(AuditEvent::getAction).containsExactly(GradingService.ACTION_GRADED,
                GradingService.ACTION_GRADED, GradingService.ACTION_REGRADED);
        assertThat(events).allSatisfy(e -> assertThat(e.getActorId()).isEqualTo(teacherId));
        assertThat(events.get(2).getDetail()).contains("score 7.00 -> 3.00 of 9.00").contains("graded -> graded");
    }

    @Test
    void invalidGradesAreRejectedAndChangeNothing() throws Exception {
        MockHttpSession student = login("gr-bad-s@example.com", Role.STUDENT);
        MockHttpSession teacher = login("gr-bad-t@example.com", Role.TEACHER);
        Course course = persistCourse("gr-invalid");
        enroll("gr-bad-s@example.com", course);
        assignTeacher("gr-bad-t@example.com", course);
        Fixture f = persistAssignment(course);
        String attemptId = submittedAttempt(student, f, false); // essay B left unanswered
        String url = "/api/v1/teacher/attempts/" + attemptId + "/grade";
        String essayA = f.essayA().getId().toString();

        json(teacher, put(url), gradeBody(null, grade(essayA, "4.5", null)), 400); // above the 4 points
        json(teacher, put(url), gradeBody(null, grade(essayA, "-1", null)), 400);
        json(teacher, put(url), gradeBody(null, grade(f.essayB().getId().toString(), "1", null)), 400); // unanswered
        json(teacher, put(url), gradeBody(null, grade(UUID.randomUUID().toString(), "1", null)), 400);
        json(teacher, put(url), gradeBody(null, grade(essayA, null, null)), 400); // nothing to change
        json(teacher, put(url), gradeBody(null, grade(essayA, "1", null), grade(essayA, "2", null)), 400);
        json(teacher, put(url), "{}", 400);
        // A valid entry next to an invalid one is not applied either.
        json(teacher, put(url), gradeBody(null, grade(essayA, "1", null), grade(f.choice().getId().toString(),
                "9", null)), 400);

        assertThat(answerRepository.findByAttemptId(UUID.fromString(attemptId)))
                .extracting(Answer::getScore).filteredOn(s -> s == null).hasSize(1);
        assertThat(auditEventRepository.findByEntityTypeAndEntityIdOrderByCreatedAt(GradingService.ENTITY_TYPE,
                UUID.fromString(attemptId))).isEmpty();

        // Unanswered manual question: grading the one essay finishes the attempt.
        json(teacher, put(url), gradeBody(null, grade(essayA, "4", null)), 200);
        mockMvc.perform(get("/api/v1/teacher/attempts/" + attemptId).session(teacher))
                .andExpect(jsonPath("$.status").value("graded")).andExpect(jsonPath("$.score").value(6.0))
                .andExpect(jsonPath("$.questions[2].answered").value(false));
    }

    @Test
    void anOpenAttemptCannotBeGradedOrOpenedByTheTeacher() throws Exception {
        MockHttpSession student = login("gr-open-s@example.com", Role.STUDENT);
        MockHttpSession teacher = login("gr-open-t@example.com", Role.TEACHER);
        Course course = persistCourse("gr-open");
        enroll("gr-open-s@example.com", course);
        assignTeacher("gr-open-t@example.com", course);
        Fixture f = persistAssignment(course);
        String started = json(student, post("/api/v1/student/assignments/" + f.assignment().getId() + "/attempts"),
                null, 201);
        String attemptId = JsonPath.read(started, "$.id");

        json(teacher, put("/api/v1/teacher/attempts/" + attemptId + "/grade"),
                gradeBody("Too early", grade(f.essayA().getId().toString(), "1", null)), 400);
        json(teacher, get("/api/v1/teacher/attempts/" + attemptId), null, 400);
        // It also stays out of the submissions list.
        mockMvc.perform(get("/api/v1/teacher/assignments/" + f.assignment().getId() + "/submissions")
                        .session(teacher))
                .andExpect(status().isOk()).andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    void theSubmissionsListShowsSubmittedAndGradedAttemptsWithPendingCounts() throws Exception {
        MockHttpSession studentA = login("gr-list-a@example.com", Role.STUDENT);
        MockHttpSession studentB = login("gr-list-b@example.com", Role.STUDENT);
        MockHttpSession teacher = login("gr-list-t@example.com", Role.TEACHER);
        Course course = persistCourse("gr-list");
        enroll("gr-list-a@example.com", course);
        enroll("gr-list-b@example.com", course);
        assignTeacher("gr-list-t@example.com", course);
        Fixture f = persistAssignment(course);
        String waiting = submittedAttempt(studentA, f, true);
        String done = submittedAttempt(studentB, f, false);
        json(teacher, put("/api/v1/teacher/attempts/" + done + "/grade"),
                gradeBody(null, grade(f.essayA().getId().toString(), "4", null)), 200);
        String base = "/api/v1/teacher/assignments/" + f.assignment().getId() + "/submissions";

        mockMvc.perform(get(base).session(teacher))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[?(@.attemptId=='" + waiting + "')].pendingAnswers").value(org.hamcrest.Matchers.contains(2)))
                .andExpect(jsonPath("$[?(@.attemptId=='" + waiting + "')].student.email")
                        .value(org.hamcrest.Matchers.contains("gr-list-a@example.com")))
                .andExpect(jsonPath("$[?(@.attemptId=='" + done + "')].status").value(org.hamcrest.Matchers.contains("graded")))
                .andExpect(jsonPath("$[?(@.attemptId=='" + done + "')].pendingAnswers").value(org.hamcrest.Matchers.contains(0)));
        mockMvc.perform(get(base + "?status=submitted").session(teacher))
                .andExpect(jsonPath("$", hasSize(1))).andExpect(jsonPath("$[0].attemptId").value(waiting))
                .andExpect(jsonPath("$[0].maxScore").value(9.0));
        mockMvc.perform(get(base + "?status=graded").session(teacher)).andExpect(jsonPath("$", hasSize(1)));
        mockMvc.perform(get(base + "?status=in_progress").session(teacher)).andExpect(status().isBadRequest());
    }

    @Test
    void onlyTheAssignedTeacherCanSeeOrGradeSubmissions() throws Exception {
        MockHttpSession student = login("gr-acc-s@example.com", Role.STUDENT);
        MockHttpSession teacher = login("gr-acc-t@example.com", Role.TEACHER);
        MockHttpSession outsider = login("gr-acc-o@example.com", Role.TEACHER);
        MockHttpSession admin = login("gr-acc-a@example.com", Role.ADMIN);
        Course course = persistCourse("gr-access");
        enroll("gr-acc-s@example.com", course);
        assignTeacher("gr-acc-t@example.com", course);
        Fixture f = persistAssignment(course);
        String attemptId = submittedAttempt(student, f, true);
        String list = "/api/v1/teacher/assignments/" + f.assignment().getId() + "/submissions";
        String attempt = "/api/v1/teacher/attempts/" + attemptId;
        String body = gradeBody(null, grade(f.essayA().getId().toString(), "1", null));

        json(outsider, get(list), null, 403);
        json(outsider, get(attempt), null, 403);
        json(outsider, put(attempt + "/grade"), body, 403);
        json(student, get(list), null, 403);
        json(student, get(attempt), null, 403);
        json(student, put(attempt + "/grade"), body, 403);
        json(admin, get(attempt), null, 403); // the teacher API is for teachers; admin grading is not part of this slice
        mockMvc.perform(get(attempt)).andExpect(status().isUnauthorized());
        mockMvc.perform(put(attempt + "/grade").with(csrf()).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isUnauthorized());
        json(teacher, get("/api/v1/teacher/attempts/" + UUID.randomUUID()), null, 404);
        json(teacher, get("/api/v1/teacher/assignments/" + UUID.randomUUID() + "/submissions"), null, 404);

        // Nothing the outsider tried changed the attempt.
        assertThat(answerRepository.findByAttemptId(UUID.fromString(attemptId)))
                .extracting(Answer::getScore).filteredOn(s -> s == null).hasSize(2);
        assertThat(auditEventRepository.findByEntityTypeAndEntityIdOrderByCreatedAt(GradingService.ENTITY_TYPE,
                UUID.fromString(attemptId))).isEmpty();
    }
}
