package com.learningplatform.backend.lesson;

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
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import com.learningplatform.backend.TestcontainersConfiguration;
import com.learningplatform.backend.course.Course;
import com.learningplatform.backend.course.CourseRepository;
import com.learningplatform.backend.course.CourseTeacher;
import com.learningplatform.backend.course.CourseTeacherRepository;
import com.learningplatform.backend.security.Role;
import com.learningplatform.backend.security.TestUsers;
import com.learningplatform.backend.security.User;
import com.learningplatform.backend.security.UserRepository;
import com.learningplatform.backend.security.UserStatus;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
@Transactional
class LessonControllerTest {

    private static final String LESSON_JSON = """
            {"title":"Greetings","sequenceNumber":1,"startsAt":"2030-01-10T10:00:00Z",
             "endsAt":"2030-01-10T11:00:00Z","meetingUrl":"https://zoom.example/j/1"}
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

    private UUID persistCourse(String slug) {
        Course course = new Course();
        course.setSlug(slug);
        course.setStatus("draft");
        course.setLevel("Beginner");
        course.setLanguage("en");
        course.setDurationWeeks(4);
        course.setSyllabusHighlights(List.of());
        course.setCreatedAt(Instant.now());
        course.setUpdatedAt(Instant.now());
        return courseRepository.save(course).getId();
    }

    private void assignTeacher(String teacherEmail, UUID courseId) {
        User teacher = userRepository.findByEmail(teacherEmail).orElseThrow();
        CourseTeacher assignment = new CourseTeacher();
        assignment.setCourse(courseRepository.findById(courseId).orElseThrow());
        assignment.setTeacher(teacher);
        assignment.setCreatedAt(Instant.now());
        courseTeacherRepository.save(assignment);
    }

    private String createLessonAs(MockHttpSession session, String baseUrl, String json) throws Exception {
        MvcResult result = mockMvc.perform(post(baseUrl)
                        .with(csrf())
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json))
                .andExpect(status().isCreated())
                .andReturn();
        String body = result.getResponse().getContentAsString();
        return com.jayway.jsonpath.JsonPath.read(body, "$.id");
    }

    @Test
    void assignedTeacherCanCreateReadUpdateAndDeleteDraftLesson() throws Exception {
        MockHttpSession teacher = login("lesson-teacher@example.com", Role.TEACHER);
        UUID courseId = persistCourse("lesson-teacher-course");
        assignTeacher("lesson-teacher@example.com", courseId);

        String lessonId = createLessonAs(teacher, "/api/v1/teacher/courses/" + courseId + "/lessons", LESSON_JSON);

        mockMvc.perform(get("/api/v1/teacher/courses/" + courseId + "/lessons").session(teacher))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].title").value("Greetings"))
                .andExpect(jsonPath("$[0].status").value("draft"))
                .andExpect(jsonPath("$[0].availabilityMode").value("sequential"));

        mockMvc.perform(patch("/api/v1/teacher/lessons/" + lessonId)
                        .with(csrf())
                        .session(teacher)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title":"Greetings and introductions","status":"published"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Greetings and introductions"))
                .andExpect(jsonPath("$.status").value("published"));

        // Published lessons can no longer be deleted.
        mockMvc.perform(delete("/api/v1/teacher/lessons/" + lessonId).with(csrf()).session(teacher))
                .andExpect(status().isBadRequest());

        mockMvc.perform(patch("/api/v1/teacher/lessons/" + lessonId)
                        .with(csrf())
                        .session(teacher)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"status":"draft"}
                                """))
                .andExpect(status().isOk());

        mockMvc.perform(delete("/api/v1/teacher/lessons/" + lessonId).with(csrf()).session(teacher))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/v1/teacher/lessons/" + lessonId).session(teacher))
                .andExpect(status().isNotFound());
    }

    @Test
    void teacherCannotTouchLessonsOfUnassignedCourse() throws Exception {
        login("assigned-owner@example.com", Role.TEACHER);
        MockHttpSession outsider = login("unassigned-teacher@example.com", Role.TEACHER);
        UUID courseId = persistCourse("not-my-course");
        assignTeacher("assigned-owner@example.com", courseId);

        // Seed a lesson directly so the id-based routes have a real target.
        Lesson lesson = new Lesson();
        lesson.setCourse(courseRepository.findById(courseId).orElseThrow());
        lesson.setTitle("Owner's lesson");
        lesson.setSequenceNumber(1);
        lesson.setStatus(LessonStatus.DRAFT);
        lesson.setAvailabilityMode("sequential");
        lesson.setCreatedAt(Instant.now());
        lesson.setUpdatedAt(Instant.now());
        UUID lessonId = lessonRepository.save(lesson).getId();

        mockMvc.perform(get("/api/v1/teacher/courses/" + courseId + "/lessons").session(outsider))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/v1/teacher/courses/" + courseId + "/lessons")
                        .with(csrf()).session(outsider)
                        .contentType(MediaType.APPLICATION_JSON).content(LESSON_JSON))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/teacher/lessons/" + lessonId).session(outsider))
                .andExpect(status().isForbidden());
        mockMvc.perform(patch("/api/v1/teacher/lessons/" + lessonId)
                        .with(csrf()).session(outsider)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"title\":\"Hijacked\"}"))
                .andExpect(status().isForbidden());
        mockMvc.perform(delete("/api/v1/teacher/lessons/" + lessonId).with(csrf()).session(outsider))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/teacher/lessons/" + lessonId + "/content").session(outsider))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/v1/teacher/lessons/" + lessonId + "/content")
                        .with(csrf()).session(outsider)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"contentType\":\"text\",\"title\":\"x\",\"bodyText\":\"y\"}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void anonymousAndStudentCannotUseTeacherOrAdminLessonApis() throws Exception {
        MockHttpSession student = login("lesson-student@example.com", Role.STUDENT);
        UUID courseId = persistCourse("anonymous-student-course");

        mockMvc.perform(get("/api/v1/teacher/courses/" + courseId + "/lessons"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/v1/admin/lessons").param("courseId", courseId.toString()))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/v1/teacher/courses/" + courseId + "/lessons").session(student))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/admin/lessons").param("courseId", courseId.toString()).session(student))
                .andExpect(status().isForbidden());
    }

    @Test
    void adminCanManageLessonsAndContentWithoutAssignment() throws Exception {
        MockHttpSession admin = login("lesson-admin@example.com", Role.ADMIN);
        UUID courseId = persistCourse("admin-lesson-course");

        String lessonId = createLessonAs(admin, "/api/v1/admin/lessons?courseId=" + courseId, LESSON_JSON);

        String contentId = createLessonAs(admin, "/api/v1/admin/lessons/" + lessonId + "/content", """
                {"contentType":"text","title":"Warm-up","bodyText":"Say hello in five ways.","sortOrder":2}
                """);
        createLessonAs(admin, "/api/v1/admin/lessons/" + lessonId + "/content", """
                {"contentType":"video","title":"Intro video","resourceUrl":"https://cdn.example/v.mp4","sortOrder":1}
                """);

        mockMvc.perform(get("/api/v1/admin/lessons/" + lessonId + "/content").session(admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].title").value("Intro video"))
                .andExpect(jsonPath("$[1].title").value("Warm-up"));

        mockMvc.perform(patch("/api/v1/admin/lessons/" + lessonId + "/content/" + contentId)
                        .with(csrf()).session(admin)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"title\":\"Warm-up (revised)\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Warm-up (revised)"));

        mockMvc.perform(delete("/api/v1/admin/lessons/" + lessonId + "/content/" + contentId)
                        .with(csrf()).session(admin))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/v1/admin/lessons/" + lessonId + "/content").session(admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    void invalidLessonDataIsRejected() throws Exception {
        MockHttpSession admin = login("lesson-validation-admin@example.com", Role.ADMIN);
        UUID courseId = persistCourse("lesson-validation-course");
        String url = "/api/v1/admin/lessons?courseId=" + courseId;

        // ends before it starts
        mockMvc.perform(post(url).with(csrf()).session(admin).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title":"Bad","sequenceNumber":1,"startsAt":"2030-01-10T11:00:00Z","endsAt":"2030-01-10T10:00:00Z"}
                                """))
                .andExpect(status().isBadRequest());
        // non-https meeting link
        mockMvc.perform(post(url).with(csrf()).session(admin).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title":"Bad","sequenceNumber":1,"meetingUrl":"http://insecure.example"}
                                """))
                .andExpect(status().isBadRequest());
        // cancellation is not available through the generic status field
        mockMvc.perform(post(url).with(csrf()).session(admin).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title":"Bad","sequenceNumber":1,"status":"cancelled"}
                                """))
                .andExpect(status().isBadRequest());

        // duplicate sequence number within the course
        createLessonAs(admin, url, LESSON_JSON);
        mockMvc.perform(post(url).with(csrf()).session(admin).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title":"Duplicate","sequenceNumber":1}
                                """))
                .andExpect(status().isBadRequest());
    }

    @Test
    void contentMustCarryThePayloadItsTypeRequires() throws Exception {
        MockHttpSession admin = login("lesson-content-admin@example.com", Role.ADMIN);
        UUID courseId = persistCourse("lesson-content-course");
        String lessonId = createLessonAs(admin, "/api/v1/admin/lessons?courseId=" + courseId, LESSON_JSON);
        String url = "/api/v1/admin/lessons/" + lessonId + "/content";

        mockMvc.perform(post(url).with(csrf()).session(admin).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"contentType\":\"text\",\"title\":\"No body\"}"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(post(url).with(csrf()).session(admin).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"contentType\":\"audio\",\"title\":\"No url\"}"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(post(url).with(csrf()).session(admin).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"contentType\":\"hologram\",\"title\":\"Unknown\",\"bodyText\":\"x\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void cancelledLessonFreesItsSequenceNumberAndCannotBeEdited() throws Exception {
        MockHttpSession admin = login("lesson-cancelled-admin@example.com", Role.ADMIN);
        UUID courseId = persistCourse("lesson-cancelled-course");
        String lessonId = createLessonAs(admin, "/api/v1/admin/lessons?courseId=" + courseId, LESSON_JSON);

        // Cancellation itself is a later slice; simulate its end state directly.
        Lesson lesson = lessonRepository.findById(UUID.fromString(lessonId)).orElseThrow();
        lesson.setStatus(LessonStatus.CANCELLED);
        lessonRepository.saveAndFlush(lesson);

        mockMvc.perform(patch("/api/v1/admin/lessons/" + lessonId)
                        .with(csrf()).session(admin)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"title\":\"Too late\"}"))
                .andExpect(status().isBadRequest());

        // A makeup can reuse sequence number 1 now that the original is cancelled.
        mockMvc.perform(post("/api/v1/admin/lessons?courseId=" + courseId)
                        .with(csrf()).session(admin).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Makeup\",\"sequenceNumber\":1}"))
                .andExpect(status().isCreated());
    }

    @Test
    void unknownCourseAndLessonReturnNotFound() throws Exception {
        MockHttpSession admin = login("lesson-notfound-admin@example.com", Role.ADMIN);

        mockMvc.perform(get("/api/v1/admin/lessons").param("courseId", UUID.randomUUID().toString()).session(admin))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/v1/admin/lessons/" + UUID.randomUUID()).session(admin))
                .andExpect(status().isNotFound());
    }
}
