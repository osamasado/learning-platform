package com.learningplatform.backend.progress;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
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
import com.learningplatform.backend.assignment.Assignment;
import com.learningplatform.backend.assignment.AssignmentRepository;
import com.learningplatform.backend.assignment.AssignmentStatus;
import com.learningplatform.backend.assignment.Question;
import com.learningplatform.backend.assignment.QuestionOption;
import com.learningplatform.backend.assignment.QuestionRepository;
import com.learningplatform.backend.assignment.QuestionType;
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

/** Strict unlocking through direct API calls, student dashboard data, and the teacher dashboard (issue #67). */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
@Transactional
class ProgressAndUnlockingControllerTest {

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
        Enrollment enrollment = new Enrollment();
        enrollment.setCourse(course);
        enrollment.setStudent(userRepository.findByEmail(studentEmail).orElseThrow());
        enrollment.setStatus(status);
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

    private Lesson persistLesson(Course course, int sequence, String status) {
        Lesson lesson = new Lesson();
        lesson.setCourse(course);
        lesson.setTitle("Lesson " + sequence);
        lesson.setSequenceNumber(sequence);
        lesson.setStatus(status);
        lesson.setAvailabilityMode("sequential");
        lesson.setCreatedAt(Instant.now());
        lesson.setUpdatedAt(Instant.now());
        return lessonRepository.save(lesson);
    }

    /**
     * A published assignment with {@code autoQuestions} single-choice questions of 2 points each and, when
     * {@code manualEssay} is set, one essay of 4 points that a teacher has to grade.
     */
    private Assignment persistAssignment(Lesson lesson, boolean required, int passPercentage, String scoring,
            int autoQuestions, boolean manualEssay, String status) {
        Assignment assignment = new Assignment();
        assignment.setLesson(lesson);
        assignment.setTitle("Quiz for lesson " + lesson.getSequenceNumber());
        assignment.setMaxAttempts(10);
        assignment.setAttemptScoring(scoring);
        assignment.setRequiredToUnlock(required);
        assignment.setPassPercentage(passPercentage);
        assignment.setStatus(status);
        assignment.setCreatedAt(Instant.now());
        assignment.setUpdatedAt(Instant.now());
        assignment = assignmentRepository.save(assignment);
        for (int i = 0; i < autoQuestions; i++) {
            Question q = question(assignment, QuestionType.SINGLE_CHOICE, "Question " + i, "2.00", i, true);
            option(q, "Right", 0, true);
            option(q, "Wrong", 1, false);
            questionRepository.saveAndFlush(q);
        }
        if (manualEssay) {
            questionRepository.saveAndFlush(question(assignment, QuestionType.SHORT_TEXT, "Essay", "4.00",
                    autoQuestions, false));
        }
        return assignment;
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

    private void option(Question question, String text, int order, boolean correct) {
        QuestionOption option = new QuestionOption();
        option.setQuestion(question);
        option.setOptionText(text);
        option.setSortOrder(order);
        option.setCorrect(correct);
        question.getOptions().add(option);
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

    private void complete(MockHttpSession student, Lesson lesson) throws Exception {
        send(student, post("/api/v1/student/lessons/" + lesson.getId() + "/complete"), null, 200);
    }

    /**
     * The student submits an attempt: every auto question is answered right or wrong, and the essay (if any)
     * is answered when {@code answerEssay} is set. Returns the attempt id.
     */
    private String attempt(MockHttpSession student, Assignment assignment, boolean right, boolean answerEssay)
            throws Exception {
        String started = send(student, post("/api/v1/student/assignments/" + assignment.getId() + "/attempts"),
                null, 201);
        String attemptId = JsonPath.read(started, "$.id");
        List<String> entries = new ArrayList<>();
        for (Question question : questionRepository.findByAssignmentId(assignment.getId())) {
            if (question.isAutoGraded()) {
                UUID option = question.getOptions().stream().filter(o -> o.isCorrect() == right).findFirst()
                        .orElseThrow().getId();
                entries.add("{\"questionId\":\"" + question.getId() + "\",\"selectedOptionIds\":[\"" + option
                        + "\"]}");
            } else if (answerEssay) {
                entries.add("{\"questionId\":\"" + question.getId() + "\",\"textResponse\":\"My essay.\"}");
            }
        }
        if (!entries.isEmpty()) {
            send(student, put("/api/v1/student/attempts/" + attemptId + "/answers"),
                    "{\"answers\":[" + String.join(",", entries) + "]}", 200);
        }
        send(student, post("/api/v1/student/attempts/" + attemptId + "/submit"), null, 200);
        return attemptId;
    }

    private void expectLockReason(MockHttpSession student, Lesson lesson, String reason) throws Exception {
        mockMvc.perform(get("/api/v1/student/lessons/" + lesson.getId()).session(student))
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.reason").value(reason));
        mockMvc.perform(get("/api/v1/student/lessons/" + lesson.getId() + "/assignments").session(student))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/v1/student/lessons/" + lesson.getId() + "/complete").with(csrf())
                        .session(student))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/student/courses/" + lesson.getCourse().getId() + "/lessons").session(student))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.id=='" + lesson.getId() + "')].lockReason").value(contains(reason)));
    }

    private void expectOpen(MockHttpSession student, Lesson lesson) throws Exception {
        mockMvc.perform(get("/api/v1/student/lessons/" + lesson.getId()).session(student))
                .andExpect(status().isOk());
    }

    @Test
    void aRequiredAssignmentMustBePassedBeforeTheNextLessonOpensEvenThroughDirectCalls() throws Exception {
        MockHttpSession student = login("un-student@example.com", Role.STUDENT);
        Course course = persistCourse("un-basic");
        enroll("un-student@example.com", course, EnrollmentStatus.ACTIVE);
        Lesson one = persistLesson(course, 1, LessonStatus.PUBLISHED);
        Lesson two = persistLesson(course, 2, LessonStatus.PUBLISHED);
        Assignment quiz = persistAssignment(one, true, 50, "highest", 2, false, AssignmentStatus.PUBLISHED);

        // Lesson 2 needs lesson 1 completed first, and that is the reason reported until then.
        expectOpen(student, one);
        expectLockReason(student, two, "previous_lesson_incomplete");
        complete(student, one);
        expectLockReason(student, two, "required_assignment_not_passed");

        // A failed attempt (0 of 4 points) does not pass.
        attempt(student, quiz, false, false);
        expectLockReason(student, two, "required_assignment_not_passed");
        // One of two right is exactly 50 percent: that passes.
        String started = send(student, post("/api/v1/student/assignments/" + quiz.getId() + "/attempts"), null, 201);
        String attemptId = JsonPath.read(started, "$.id");
        List<Question> questions = questionRepository.findByAssignmentId(quiz.getId());
        UUID right = questions.get(0).getOptions().stream().filter(QuestionOption::isCorrect).findFirst().orElseThrow()
                .getId();
        send(student, put("/api/v1/student/attempts/" + attemptId + "/answers"),
                "{\"answers\":[{\"questionId\":\"" + questions.get(0).getId() + "\",\"selectedOptionIds\":[\""
                        + right + "\"]}]}", 200);
        send(student, post("/api/v1/student/attempts/" + attemptId + "/submit"), null, 200);

        expectOpen(student, two);
        mockMvc.perform(get("/api/v1/student/assignments/" + quiz.getId()).session(student))
                .andExpect(jsonPath("$.score").value(2.0)).andExpect(jsonPath("$.passed").value(true))
                .andExpect(jsonPath("$.passPercentage").value(50));
    }

    @Test
    void thePassMarkIsAShareOfTheMaximumScoreAndAttemptsFollowTheScoringPolicy() throws Exception {
        MockHttpSession student = login("un-policy@example.com", Role.STUDENT);
        Course course = persistCourse("un-policy");
        enroll("un-policy@example.com", course, EnrollmentStatus.ACTIVE);
        Lesson one = persistLesson(course, 1, LessonStatus.PUBLISHED);
        Lesson two = persistLesson(course, 2, LessonStatus.PUBLISHED);
        Assignment quiz = persistAssignment(one, true, 100, "highest", 1, false, AssignmentStatus.PUBLISHED);
        complete(student, one);

        attempt(student, quiz, false, false);
        expectLockReason(student, two, "required_assignment_not_passed");
        attempt(student, quiz, true, false); // highest: the perfect attempt counts
        expectOpen(student, two);

        // With "latest" the later failure takes the unlock away again.
        quiz.setAttemptScoring("latest");
        assignmentRepository.saveAndFlush(quiz);
        attempt(student, quiz, false, false);
        expectLockReason(student, two, "required_assignment_not_passed");
        attempt(student, quiz, true, false);
        expectOpen(student, two);
    }

    @Test
    void anAttemptWaitingForATeacherDoesNotCountUntilItIsGradedAsPassed() throws Exception {
        MockHttpSession student = login("un-wait-s@example.com", Role.STUDENT);
        MockHttpSession teacher = login("un-wait-t@example.com", Role.TEACHER);
        Course course = persistCourse("un-wait");
        enroll("un-wait-s@example.com", course, EnrollmentStatus.ACTIVE);
        assignTeacher("un-wait-t@example.com", course);
        Lesson one = persistLesson(course, 1, LessonStatus.PUBLISHED);
        Lesson two = persistLesson(course, 2, LessonStatus.PUBLISHED);
        Assignment essay = persistAssignment(one, true, 50, "highest", 0, true, AssignmentStatus.PUBLISHED);
        complete(student, one);

        String attemptId = attempt(student, essay, true, true); // submitted, waiting for the teacher
        expectLockReason(student, two, "required_assignment_not_passed");

        Question essayQuestion = questionRepository.findByAssignmentId(essay.getId()).get(0);
        send(teacher, put("/api/v1/teacher/attempts/" + attemptId + "/grade"), "{\"answers\":[{\"questionId\":\""
                + essayQuestion.getId() + "\",\"score\":1}]}", 200); // 1 of 4 is below 50 percent
        expectLockReason(student, two, "required_assignment_not_passed");
        send(teacher, put("/api/v1/teacher/attempts/" + attemptId + "/grade"), "{\"answers\":[{\"questionId\":\""
                + essayQuestion.getId() + "\",\"score\":3}]}", 200);
        expectOpen(student, two);
    }

    @Test
    void onlyPublishedRequiredAssignmentsOfThePreviousLessonBlock() throws Exception {
        MockHttpSession student = login("un-scope@example.com", Role.STUDENT);
        Course course = persistCourse("un-scope");
        enroll("un-scope@example.com", course, EnrollmentStatus.ACTIVE);
        Lesson one = persistLesson(course, 1, LessonStatus.PUBLISHED);
        Lesson two = persistLesson(course, 2, LessonStatus.PUBLISHED);
        Lesson three = persistLesson(course, 3, LessonStatus.PUBLISHED);
        persistAssignment(one, true, 50, "highest", 1, false, AssignmentStatus.DRAFT); // draft: ignored
        persistAssignment(one, false, 50, "highest", 1, false, AssignmentStatus.PUBLISHED); // optional: ignored
        Assignment gate = persistAssignment(two, true, 50, "highest", 1, false, AssignmentStatus.PUBLISHED);

        complete(student, one);
        expectOpen(student, two); // nothing required on lesson 1 blocks it
        complete(student, two);
        expectLockReason(student, three, "required_assignment_not_passed"); // only the previous lesson's gate

        attempt(student, gate, true, false);
        expectOpen(student, three);
    }

    @Test
    void aGateOnACancelledLessonIsSkippedAndTheNextLessonFollowsTheLastLiveOne() throws Exception {
        MockHttpSession student = login("un-cancel@example.com", Role.STUDENT);
        Course course = persistCourse("un-cancel");
        enroll("un-cancel@example.com", course, EnrollmentStatus.ACTIVE);
        Lesson one = persistLesson(course, 1, LessonStatus.PUBLISHED);
        Lesson cancelled = persistLesson(course, 2, LessonStatus.CANCELLED);
        Lesson three = persistLesson(course, 3, LessonStatus.PUBLISHED);
        persistAssignment(cancelled, true, 50, "highest", 1, false, AssignmentStatus.PUBLISHED);

        complete(student, one);
        expectOpen(student, three);
    }

    @Test
    void passMarkIsAuthoredWithDefaultsAndValidation() throws Exception {
        MockHttpSession admin = login("un-admin@example.com", Role.ADMIN);
        Course course = persistCourse("un-author");
        Lesson lesson = persistLesson(course, 1, LessonStatus.DRAFT);
        String created = send(admin, post("/api/v1/admin/assignments?lessonId=" + lesson.getId()),
                "{\"title\":\"Gate\",\"requiredToUnlock\":true}", 201);
        String id = JsonPath.read(created, "$.id");
        assertThat((Integer) JsonPath.read(created, "$.passPercentage")).isEqualTo(50);

        String updated = send(admin, patch("/api/v1/admin/assignments/" + id), "{\"passPercentage\":80}", 200);
        assertThat((Integer) JsonPath.read(updated, "$.passPercentage")).isEqualTo(80);
        send(admin, patch("/api/v1/admin/assignments/" + id), "{\"passPercentage\":101}", 400);
        send(admin, patch("/api/v1/admin/assignments/" + id), "{\"passPercentage\":-1}", 400);
        send(admin, post("/api/v1/admin/assignments?lessonId=" + lesson.getId()),
                "{\"title\":\"Bad\",\"passPercentage\":150}", 400);
    }

    @Test
    void theStudentDashboardShowsOnlyActiveCoursesWithProgressAndTheNextLesson() throws Exception {
        MockHttpSession student = login("db-student@example.com", Role.STUDENT);
        Course active = persistCourse("db-active");
        Course withdrawn = persistCourse("db-withdrawn");
        persistCourse("db-other");
        enroll("db-student@example.com", active, EnrollmentStatus.ACTIVE);
        enroll("db-student@example.com", withdrawn, EnrollmentStatus.CANCELLED);
        Lesson one = persistLesson(active, 1, LessonStatus.PUBLISHED);
        persistLesson(active, 2, LessonStatus.PUBLISHED);
        persistLesson(active, 3, LessonStatus.CANCELLED); // does not count
        persistLesson(active, 4, LessonStatus.DRAFT); // invisible
        persistLesson(withdrawn, 1, LessonStatus.PUBLISHED);

        mockMvc.perform(get("/api/v1/student/courses").session(student))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].slug").value("db-active"))
                .andExpect(jsonPath("$[0].totalLessons").value(2))
                .andExpect(jsonPath("$[0].completedLessons").value(0))
                .andExpect(jsonPath("$[0].percentComplete").value(0))
                .andExpect(jsonPath("$[0].nextLesson.id").value(one.getId().toString()));

        complete(student, one);
        mockMvc.perform(get("/api/v1/student/courses").session(student))
                .andExpect(jsonPath("$[0].completedLessons").value(1))
                .andExpect(jsonPath("$[0].percentComplete").value(50))
                .andExpect(jsonPath("$[0].nextLesson.sequenceNumber").value(2));
    }

    @Test
    void courseProgressListsLessonsAssignmentStatusAndHidesAssignmentsOfLockedLessons() throws Exception {
        MockHttpSession student = login("pr-student@example.com", Role.STUDENT);
        Course course = persistCourse("pr-course");
        enroll("pr-student@example.com", course, EnrollmentStatus.ACTIVE);
        Lesson one = persistLesson(course, 1, LessonStatus.PUBLISHED);
        Lesson two = persistLesson(course, 2, LessonStatus.PUBLISHED);
        Assignment gate = persistAssignment(one, true, 50, "highest", 2, false, AssignmentStatus.PUBLISHED);
        persistAssignment(two, false, 50, "highest", 1, false, AssignmentStatus.PUBLISHED); // lesson 2 is locked
        String url = "/api/v1/student/courses/" + course.getId() + "/progress";

        mockMvc.perform(get(url).session(student))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalLessons").value(2))
                .andExpect(jsonPath("$.lessons", hasSize(2)))
                .andExpect(jsonPath("$.lessons[1].locked").value(true))
                .andExpect(jsonPath("$.nextLesson.id").value(one.getId().toString()))
                .andExpect(jsonPath("$.assignments", hasSize(1)))
                .andExpect(jsonPath("$.assignments[0].assignmentId").value(gate.getId().toString()))
                .andExpect(jsonPath("$.assignments[0].status").value("not_started"))
                .andExpect(jsonPath("$.assignments[0].score").value(nullValue()))
                .andExpect(jsonPath("$.assignments[0].maxScore").value(4.0))
                .andExpect(jsonPath("$.assignments[0].passed").value(false));

        attempt(student, gate, true, false);
        complete(student, one);
        mockMvc.perform(get(url).session(student))
                .andExpect(jsonPath("$.completedLessons").value(1))
                .andExpect(jsonPath("$.percentComplete").value(50))
                .andExpect(jsonPath("$.nextLesson.id").value(two.getId().toString()))
                .andExpect(jsonPath("$.assignments", hasSize(2)))
                .andExpect(jsonPath("$.assignments[0].status").value("graded"))
                .andExpect(jsonPath("$.assignments[0].attemptsUsed").value(1))
                .andExpect(jsonPath("$.assignments[0].score").value(4.0))
                .andExpect(jsonPath("$.assignments[0].passed").value(true));
    }

    @Test
    void courseProgressRespectsOwnershipAndEnrollment() throws Exception {
        MockHttpSession student = login("pr-own-a@example.com", Role.STUDENT);
        login("pr-own-b@example.com", Role.STUDENT);
        MockHttpSession teacher = login("pr-own-t@example.com", Role.TEACHER);
        Course course = persistCourse("pr-own");
        enroll("pr-own-b@example.com", course, EnrollmentStatus.ACTIVE); // student A is not enrolled
        persistLesson(course, 1, LessonStatus.PUBLISHED);
        String url = "/api/v1/student/courses/" + course.getId() + "/progress";

        mockMvc.perform(get(url).session(student)).andExpect(status().isForbidden());
        mockMvc.perform(get(url).session(teacher)).andExpect(status().isForbidden());
        mockMvc.perform(get(url)).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/v1/student/courses/" + UUID.randomUUID() + "/progress").session(student))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/v1/student/courses")).andExpect(status().isUnauthorized());
    }

    @Test
    void theTeacherDashboardShowsPendingGradingAndCourseProgressForAssignedCoursesOnly() throws Exception {
        MockHttpSession studentA = login("td-a@example.com", Role.STUDENT);
        MockHttpSession studentB = login("td-b@example.com", Role.STUDENT);
        MockHttpSession teacher = login("td-teacher@example.com", Role.TEACHER);
        MockHttpSession outsider = login("td-outsider@example.com", Role.TEACHER);
        Course mine = persistCourse("td-mine");
        Course others = persistCourse("td-others");
        enroll("td-a@example.com", mine, EnrollmentStatus.ACTIVE);
        enroll("td-b@example.com", mine, EnrollmentStatus.ACTIVE);
        assignTeacher("td-teacher@example.com", mine);
        assignTeacher("td-outsider@example.com", others);
        Lesson one = persistLesson(mine, 1, LessonStatus.PUBLISHED);
        persistLesson(mine, 2, LessonStatus.PUBLISHED);
        Assignment essay = persistAssignment(one, true, 50, "highest", 0, true, AssignmentStatus.PUBLISHED);
        Lesson foreign = persistLesson(others, 1, LessonStatus.PUBLISHED);
        persistAssignment(foreign, false, 50, "highest", 0, true, AssignmentStatus.PUBLISHED);

        complete(studentA, one);
        String waiting = attempt(studentA, essay, true, true);
        attempt(studentB, essay, true, true);

        mockMvc.perform(get("/api/v1/teacher/dashboard").session(teacher))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.pendingGradingTotal").value(2))
                .andExpect(jsonPath("$.courses", hasSize(1)))
                .andExpect(jsonPath("$.courses[0].slug").value("td-mine"))
                .andExpect(jsonPath("$.courses[0].activeStudents").value(2))
                .andExpect(jsonPath("$.courses[0].lessons").value(2))
                .andExpect(jsonPath("$.courses[0].averageCompletionPercent").value(25)) // (50 + 0) / 2
                .andExpect(jsonPath("$.courses[0].pendingGrading").value(2))
                .andExpect(jsonPath("$.pendingSubmissions", hasSize(2)))
                .andExpect(jsonPath("$.pendingSubmissions[0].attemptId").value(waiting))
                .andExpect(jsonPath("$.pendingSubmissions[0].student.email").value("td-a@example.com"))
                .andExpect(jsonPath("$.pendingSubmissions[0].assignmentTitle").value(essay.getTitle()));
        // The other teacher sees only their own course and its one pending attempt count (none yet).
        mockMvc.perform(get("/api/v1/teacher/dashboard").session(outsider))
                .andExpect(jsonPath("$.courses", hasSize(1)))
                .andExpect(jsonPath("$.courses[0].slug").value("td-others"))
                .andExpect(jsonPath("$.pendingGradingTotal").value(0))
                .andExpect(jsonPath("$.pendingSubmissions", hasSize(0)));

        mockMvc.perform(get("/api/v1/teacher/courses/" + mine.getId() + "/progress").session(teacher))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalLessons").value(2))
                .andExpect(jsonPath("$.requiredAssignments").value(1))
                .andExpect(jsonPath("$.students", hasSize(2)))
                .andExpect(jsonPath("$.students[?(@.email=='td-a@example.com')].completedLessons")
                        .value(contains(1)))
                .andExpect(jsonPath("$.students[?(@.email=='td-a@example.com')].percentComplete")
                        .value(contains(50)))
                .andExpect(jsonPath("$.students[?(@.email=='td-a@example.com')].requiredAssignmentsPassed")
                        .value(contains(0)))
                .andExpect(jsonPath("$.students[?(@.email=='td-b@example.com')].completedLessons")
                        .value(contains(0)));
        mockMvc.perform(get("/api/v1/teacher/courses/" + mine.getId() + "/progress").session(outsider))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/teacher/dashboard").session(studentB)).andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/teacher/courses/" + mine.getId() + "/progress").session(studentB))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/teacher/dashboard")).andExpect(status().isUnauthorized());
    }
}
