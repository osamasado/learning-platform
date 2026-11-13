package com.learningplatform.backend.assignment;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import com.jayway.jsonpath.JsonPath;
import com.learningplatform.backend.TestcontainersConfiguration;
import com.learningplatform.backend.course.Course;
import com.learningplatform.backend.course.CourseRepository;
import com.learningplatform.backend.course.CourseTeacher;
import com.learningplatform.backend.course.CourseTeacherRepository;
import com.learningplatform.backend.lesson.Lesson;
import com.learningplatform.backend.lesson.LessonRepository;
import com.learningplatform.backend.lesson.LessonStatus;
import com.learningplatform.backend.security.Role;
import com.learningplatform.backend.security.TestUsers;
import com.learningplatform.backend.security.UserRepository;
import com.learningplatform.backend.security.UserStatus;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
@Transactional
class AssignmentControllerTest {

    private static final String ASSIGNMENT_JSON = """
            {"title":"Greetings quiz","instructions":"Answer all questions","maxAttempts":2,
             "attemptScoring":"latest","requiredToUnlock":true}
            """;
    private static final String SINGLE_CHOICE = """
            {"questionType":"single_choice","prompt":"Capital of Germany?","points":2,
             "options":[{"text":"Berlin","correct":true},{"text":"Paris","correct":false}]}
            """;
    private static final String MULTIPLE_CHOICE = """
            {"questionType":"multiple_choice","prompt":"Pick the greetings","points":3,
             "options":[{"text":"Hallo","correct":true},{"text":"Tschuess","correct":false},
                        {"text":"Guten Tag","correct":true}]}
            """;
    private static final String TRUE_FALSE = """
            {"questionType":"true_false","prompt":"Berlin is in Germany","points":1,
             "options":[{"text":"True","correct":true},{"text":"False","correct":false}]}
            """;
    private static final String SHORT_TEXT = """
            {"questionType":"short_text","prompt":"Say hello in German","points":1.5,
             "acceptedAnswers":["Hallo"," Guten Tag "]}
            """;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private CourseRepository courseRepository;

    @Autowired
    private CourseTeacherRepository courseTeacherRepository;

    @Autowired
    private LessonRepository lessonRepository;

    @Autowired
    private AssignmentRepository assignmentRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @jakarta.persistence.PersistenceContext
    private jakarta.persistence.EntityManager entityManager;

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
        course.setStatus("draft");
        course.setLevel("Beginner");
        course.setLanguage("en");
        course.setDurationWeeks(4);
        course.setSyllabusHighlights(List.of());
        course.setCreatedAt(Instant.now());
        course.setUpdatedAt(Instant.now());
        return courseRepository.save(course);
    }

    private void assignTeacher(String teacherEmail, Course course) {
        CourseTeacher assignment = new CourseTeacher();
        assignment.setCourse(course);
        assignment.setTeacher(userRepository.findByEmail(teacherEmail).orElseThrow());
        assignment.setCreatedAt(Instant.now());
        courseTeacherRepository.save(assignment);
    }

    private Lesson persistLesson(Course course, int sequence, String status) {
        Lesson lesson = new Lesson();
        lesson.setCourse(course);
        lesson.setTitle("Lesson " + sequence);
        lesson.setSequenceNumber(sequence);
        lesson.setStatus(status);
        lesson.setAvailabilityMode("always");
        lesson.setCreatedAt(Instant.now());
        lesson.setUpdatedAt(Instant.now());
        return lessonRepository.save(lesson);
    }

    private String json(MockHttpSession session, org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder builder,
            String body, int expectedStatus) throws Exception {
        MvcResult result = mockMvc.perform(builder.with(csrf()).session(session)
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().is(expectedStatus))
                .andReturn();
        return result.getResponse().getContentAsString();
    }

    private String createAssignment(MockHttpSession teacher, UUID lessonId) throws Exception {
        return JsonPath.read(json(teacher, post("/api/v1/teacher/lessons/" + lessonId + "/assignments"),
                ASSIGNMENT_JSON, 201), "$.id");
    }

    private String addQuestion(MockHttpSession teacher, String assignmentId, String body) throws Exception {
        return JsonPath.read(json(teacher, post("/api/v1/teacher/assignments/" + assignmentId + "/questions"),
                body, 201), "$.id");
    }

    @Test
    void assignedTeacherAuthorsAnAssignmentWithAllQuestionTypesAndPublishesIt() throws Exception {
        MockHttpSession teacher = login("as-teacher@example.com", Role.TEACHER);
        Course course = persistCourse("as-author");
        assignTeacher("as-teacher@example.com", course);
        Lesson lesson = persistLesson(course, 1, LessonStatus.DRAFT);

        String assignmentId = createAssignment(teacher, lesson.getId());
        addQuestion(teacher, assignmentId, SINGLE_CHOICE);
        addQuestion(teacher, assignmentId, MULTIPLE_CHOICE);
        addQuestion(teacher, assignmentId, TRUE_FALSE);
        addQuestion(teacher, assignmentId, SHORT_TEXT);

        mockMvc.perform(get("/api/v1/teacher/assignments/" + assignmentId).session(teacher))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Greetings quiz"))
                .andExpect(jsonPath("$.status").value("draft"))
                .andExpect(jsonPath("$.maxAttempts").value(2))
                .andExpect(jsonPath("$.attemptScoring").value("latest"))
                .andExpect(jsonPath("$.requiredToUnlock").value(true))
                .andExpect(jsonPath("$.maxScore").value(7.5))
                .andExpect(jsonPath("$.questions", hasSize(4)))
                .andExpect(jsonPath("$.questions[0].questionType").value("single_choice"))
                .andExpect(jsonPath("$.questions[0].sortOrder").value(0))
                .andExpect(jsonPath("$.questions[0].options[0].text").value("Berlin"))
                .andExpect(jsonPath("$.questions[0].options[0].correct").value(true))
                .andExpect(jsonPath("$.questions[1].sortOrder").value(1))
                .andExpect(jsonPath("$.questions[3].autoGraded").value(true))
                .andExpect(jsonPath("$.questions[3].acceptedAnswers[1]").value("Guten Tag"));

        json(teacher, patch("/api/v1/teacher/assignments/" + assignmentId), """
                {"status":"published"}
                """, 200);
        mockMvc.perform(get("/api/v1/teacher/lessons/" + lesson.getId() + "/assignments").session(teacher))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].status").value("published"));
    }

    @Test
    void defaultsApplyWhenOptionalFieldsAreOmitted() throws Exception {
        MockHttpSession teacher = login("as-defaults-teacher@example.com", Role.TEACHER);
        Course course = persistCourse("as-defaults");
        assignTeacher("as-defaults-teacher@example.com", course);
        Lesson lesson = persistLesson(course, 1, LessonStatus.DRAFT);

        mockMvc.perform(post("/api/v1/teacher/lessons/" + lesson.getId() + "/assignments")
                        .with(csrf()).session(teacher).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Minimal\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.maxAttempts").value(1))
                .andExpect(jsonPath("$.attemptScoring").value("highest"))
                .andExpect(jsonPath("$.requiredToUnlock").value(false))
                .andExpect(jsonPath("$.status").value("draft"))
                .andExpect(jsonPath("$.maxScore").value(0));
    }

    @Test
    void invalidQuestionShapesAreRejected() throws Exception {
        MockHttpSession teacher = login("as-invalid-teacher@example.com", Role.TEACHER);
        Course course = persistCourse("as-invalid");
        assignTeacher("as-invalid-teacher@example.com", course);
        String assignmentId = createAssignment(teacher, persistLesson(course, 1, LessonStatus.DRAFT).getId());
        String url = "/api/v1/teacher/assignments/" + assignmentId + "/questions";

        // two correct options on single choice
        json(teacher, post(url), """
                {"questionType":"single_choice","prompt":"p","points":1,
                 "options":[{"text":"a","correct":true},{"text":"b","correct":true}]}
                """, 400);
        // single choice with one option
        json(teacher, post(url), """
                {"questionType":"single_choice","prompt":"p","points":1,"options":[{"text":"a","correct":true}]}
                """, 400);
        // multiple choice without a correct option
        json(teacher, post(url), """
                {"questionType":"multiple_choice","prompt":"p","points":1,
                 "options":[{"text":"a","correct":false},{"text":"b","correct":false}]}
                """, 400);
        // true/false with three options
        json(teacher, post(url), """
                {"questionType":"true_false","prompt":"p","points":1,
                 "options":[{"text":"a","correct":true},{"text":"b","correct":false},{"text":"c","correct":false}]}
                """, 400);
        // short text with options
        json(teacher, post(url), """
                {"questionType":"short_text","prompt":"p","points":1,"options":[{"text":"a","correct":true}]}
                """, 400);
        // accepted answers on a choice question
        json(teacher, post(url), """
                {"questionType":"single_choice","prompt":"p","points":1,"acceptedAnswers":["x"],
                 "options":[{"text":"a","correct":true},{"text":"b","correct":false}]}
                """, 400);
        // bean validation: unknown type, zero points, blank prompt, blank option
        json(teacher, post(url), "{\"questionType\":\"essay\",\"prompt\":\"p\",\"points\":1}", 400);
        json(teacher, post(url), "{\"questionType\":\"short_text\",\"prompt\":\"p\",\"points\":0}", 400);
        json(teacher, post(url), "{\"questionType\":\"short_text\",\"prompt\":\" \",\"points\":1}", 400);
        json(teacher, post(url), """
                {"questionType":"single_choice","prompt":"p","points":1,
                 "options":[{"text":" ","correct":true},{"text":"b","correct":false}]}
                """, 400);

        mockMvc.perform(get("/api/v1/teacher/assignments/" + assignmentId).session(teacher))
                .andExpect(jsonPath("$.questions", hasSize(0)));
    }

    @Test
    void shortTextWithoutAcceptedAnswersNeedsManualGrading() throws Exception {
        MockHttpSession teacher = login("as-manual-teacher@example.com", Role.TEACHER);
        Course course = persistCourse("as-manual");
        assignTeacher("as-manual-teacher@example.com", course);
        String assignmentId = createAssignment(teacher, persistLesson(course, 1, LessonStatus.DRAFT).getId());

        json(teacher, post("/api/v1/teacher/assignments/" + assignmentId + "/questions"), """
                {"questionType":"short_text","prompt":"Describe your day","points":5}
                """, 201);

        mockMvc.perform(get("/api/v1/teacher/assignments/" + assignmentId).session(teacher))
                .andExpect(jsonPath("$.questions[0].autoGraded").value(false))
                .andExpect(jsonPath("$.questions[0].acceptedAnswers", hasSize(0)));
    }

    @Test
    void updatingAQuestionReplacesOptionsAndRevalidates() throws Exception {
        MockHttpSession teacher = login("as-update-teacher@example.com", Role.TEACHER);
        Course course = persistCourse("as-update");
        assignTeacher("as-update-teacher@example.com", course);
        String assignmentId = createAssignment(teacher, persistLesson(course, 1, LessonStatus.DRAFT).getId());
        String questionId = addQuestion(teacher, assignmentId, SINGLE_CHOICE);
        String url = "/api/v1/teacher/assignments/" + assignmentId + "/questions/" + questionId;

        json(teacher, patch(url), """
                {"prompt":"Capital of France?","points":4,
                 "options":[{"text":"Paris","correct":true},{"text":"Berlin","correct":false},
                            {"text":"Rome","correct":false}]}
                """, 200);
        // only the prompt changes: options are kept
        json(teacher, patch(url), "{\"prompt\":\"Capital of France, please?\"}", 200);
        // an update that would leave two correct options is rejected and nothing changes
        json(teacher, patch(url), """
                {"options":[{"text":"a","correct":true},{"text":"b","correct":true}]}
                """, 400);

        mockMvc.perform(get("/api/v1/teacher/assignments/" + assignmentId).session(teacher))
                .andExpect(jsonPath("$.maxScore").value(4))
                .andExpect(jsonPath("$.questions[0].prompt").value("Capital of France, please?"))
                .andExpect(jsonPath("$.questions[0].options", hasSize(3)))
                .andExpect(jsonPath("$.questions[0].options[0].text").value("Paris"))
                .andExpect(jsonPath("$.questions[0].options[0].correct").value(true));
    }

    @Test
    void publishingNeedsAQuestionAndPublishedAssignmentsKeepAtLeastOne() throws Exception {
        MockHttpSession teacher = login("as-publish-teacher@example.com", Role.TEACHER);
        Course course = persistCourse("as-publish");
        assignTeacher("as-publish-teacher@example.com", course);
        String assignmentId = createAssignment(teacher, persistLesson(course, 1, LessonStatus.DRAFT).getId());
        String url = "/api/v1/teacher/assignments/" + assignmentId;

        json(teacher, patch(url), "{\"status\":\"published\"}", 400);
        String questionId = addQuestion(teacher, assignmentId, TRUE_FALSE);
        json(teacher, patch(url), "{\"status\":\"published\"}", 200);

        // cannot delete a published assignment, nor remove its last question
        mockMvc.perform(delete(url).with(csrf()).session(teacher)).andExpect(status().isBadRequest());
        mockMvc.perform(delete(url + "/questions/" + questionId).with(csrf()).session(teacher))
                .andExpect(status().isBadRequest());

        json(teacher, patch(url), "{\"status\":\"draft\"}", 200);
        mockMvc.perform(delete(url + "/questions/" + questionId).with(csrf()).session(teacher))
                .andExpect(status().isNoContent());
        mockMvc.perform(delete(url).with(csrf()).session(teacher)).andExpect(status().isNoContent());
        mockMvc.perform(get(url).session(teacher)).andExpect(status().isNotFound());
    }

    @Test
    void aCancelledLessonCannotGetOrChangeAssignments() throws Exception {
        MockHttpSession teacher = login("as-cancelled-teacher@example.com", Role.TEACHER);
        Course course = persistCourse("as-cancelled");
        assignTeacher("as-cancelled-teacher@example.com", course);
        Lesson lesson = persistLesson(course, 1, LessonStatus.DRAFT);
        String assignmentId = createAssignment(teacher, lesson.getId());
        lesson.setStatus(LessonStatus.CANCELLED);
        lessonRepository.save(lesson);

        json(teacher, post("/api/v1/teacher/lessons/" + lesson.getId() + "/assignments"), ASSIGNMENT_JSON, 400);
        json(teacher, post("/api/v1/teacher/assignments/" + assignmentId + "/questions"), SINGLE_CHOICE, 400);
        json(teacher, patch("/api/v1/teacher/assignments/" + assignmentId), "{\"title\":\"New\"}", 400);
    }

    @Test
    void deletingADraftLessonRemovesItsAssignmentsAndQuestions() throws Exception {
        MockHttpSession teacher = login("as-cascade-teacher@example.com", Role.TEACHER);
        Course course = persistCourse("as-cascade");
        assignTeacher("as-cascade-teacher@example.com", course);
        Lesson lesson = persistLesson(course, 1, LessonStatus.DRAFT);
        String assignmentId = createAssignment(teacher, lesson.getId());
        addQuestion(teacher, assignmentId, SINGLE_CHOICE);
        // The database cascade is invisible to the test session, so start from a clean persistence context.
        entityManager.flush();
        entityManager.clear();

        mockMvc.perform(delete("/api/v1/teacher/lessons/" + lesson.getId()).with(csrf()).session(teacher))
                .andExpect(status().isNoContent());
        entityManager.flush();
        entityManager.clear();

        org.assertj.core.api.Assertions.assertThat(assignmentRepository.findById(UUID.fromString(assignmentId)))
                .isEmpty();
    }

    @Test
    void teachersCannotTouchAssignmentsOfUnassignedCourses() throws Exception {
        MockHttpSession owner = login("as-owner@example.com", Role.TEACHER);
        MockHttpSession outsider = login("as-outsider@example.com", Role.TEACHER);
        Course course = persistCourse("as-ownership");
        assignTeacher("as-owner@example.com", course);
        Lesson lesson = persistLesson(course, 1, LessonStatus.DRAFT);
        String assignmentId = createAssignment(owner, lesson.getId());
        String questionId = addQuestion(owner, assignmentId, SINGLE_CHOICE);
        String lessonUrl = "/api/v1/teacher/lessons/" + lesson.getId() + "/assignments";
        String url = "/api/v1/teacher/assignments/" + assignmentId;

        mockMvc.perform(get(lessonUrl).session(outsider)).andExpect(status().isForbidden());
        json(outsider, post(lessonUrl), ASSIGNMENT_JSON, 403);
        mockMvc.perform(get(url).session(outsider)).andExpect(status().isForbidden());
        json(outsider, patch(url), "{\"title\":\"Hacked\"}", 403);
        json(outsider, post(url + "/questions"), SINGLE_CHOICE, 403);
        json(outsider, patch(url + "/questions/" + questionId), "{\"prompt\":\"Hacked\"}", 403);
        mockMvc.perform(delete(url + "/questions/" + questionId).with(csrf()).session(outsider))
                .andExpect(status().isForbidden());
        mockMvc.perform(delete(url).with(csrf()).session(outsider)).andExpect(status().isForbidden());

        mockMvc.perform(get(url).session(owner)).andExpect(jsonPath("$.title").value("Greetings quiz"));
    }

    @Test
    void unknownIdsGive404ForAssignedTeachers() throws Exception {
        MockHttpSession teacher = login("as-404-teacher@example.com", Role.TEACHER);

        mockMvc.perform(get("/api/v1/teacher/assignments/" + UUID.randomUUID()).session(teacher))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/v1/teacher/lessons/" + UUID.randomUUID() + "/assignments").session(teacher))
                .andExpect(status().isNotFound());
    }

    @Test
    void anonymousUsersAndStudentsAreRejected() throws Exception {
        MockHttpSession student = login("as-student@example.com", Role.STUDENT);
        UUID id = UUID.randomUUID();

        mockMvc.perform(get("/api/v1/teacher/assignments/" + id)).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/v1/admin/assignments").param("lessonId", id.toString()))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/v1/teacher/assignments/" + id).session(student)).andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/admin/assignments").param("lessonId", id.toString()).session(student))
                .andExpect(status().isForbidden());
    }

    @Test
    void adminCanManageAssignmentsWithoutBeingAssigned() throws Exception {
        MockHttpSession admin = login("as-admin@example.com", Role.ADMIN);
        Course course = persistCourse("as-admin");
        Lesson lesson = persistLesson(course, 1, LessonStatus.DRAFT);

        String assignmentId = JsonPath.read(json(admin,
                post("/api/v1/admin/assignments").param("lessonId", lesson.getId().toString()),
                ASSIGNMENT_JSON, 201), "$.id");
        String questionId = JsonPath.read(json(admin,
                post("/api/v1/admin/assignments/" + assignmentId + "/questions"), SHORT_TEXT, 201), "$.id");
        json(admin, patch("/api/v1/admin/assignments/" + assignmentId + "/questions/" + questionId),
                "{\"points\":3}", 200);
        json(admin, patch("/api/v1/admin/assignments/" + assignmentId), "{\"status\":\"published\"}", 200);

        mockMvc.perform(get("/api/v1/admin/assignments").param("lessonId", lesson.getId().toString()).session(admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].maxScore").value(3))
                .andExpect(jsonPath("$[0].status").value("published"));
    }
}
