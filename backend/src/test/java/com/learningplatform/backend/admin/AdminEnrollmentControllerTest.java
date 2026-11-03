package com.learningplatform.backend.admin;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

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
import com.learningplatform.backend.enrollment.EnrollmentRepository;
import com.learningplatform.backend.security.Role;
import com.learningplatform.backend.security.TestUsers;
import com.learningplatform.backend.security.User;
import com.learningplatform.backend.security.UserRepository;
import com.learningplatform.backend.security.UserStatus;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
@Transactional
class AdminEnrollmentControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private CourseRepository courseRepository;

    @Autowired
    private EnrollmentRepository enrollmentRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private MockHttpSession loginAsAdmin(String email) throws Exception {
        userRepository.save(TestUsers.build(email, passwordEncoder.encode("correct-password"), Role.ADMIN,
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

    private UUID persistDraftCourse(String slug) {
        Course course = new Course();
        course.setSlug(slug);
        course.setStatus("draft");
        course.setLevel("Beginner");
        course.setLanguage("en");
        course.setDurationWeeks(4);
        course.setSyllabusHighlights(java.util.List.of());
        course.setCreatedAt(java.time.Instant.now());
        course.setUpdatedAt(java.time.Instant.now());
        return courseRepository.save(course).getId();
    }

    private UUID persistUser(String email, String role) {
        return userRepository.save(TestUsers.build(email, "hashed-password", role, UserStatus.ACTIVE)).getId();
    }

    private String createEnrollmentJson(UUID courseId, UUID studentId) {
        return """
                {"courseId":"%s","studentId":"%s"}
                """.formatted(courseId, studentId);
    }

    @Test
    void createEnrollmentPersistsPendingPayment() throws Exception {
        MockHttpSession adminSession = loginAsAdmin("admin-create-enrollment@example.com");
        UUID courseId = persistDraftCourse("enroll-create-course");
        UUID studentId = persistUser("enroll-create-student@example.com", Role.STUDENT);

        mockMvc.perform(post("/api/v1/admin/enrollments")
                        .with(csrf())
                        .session(adminSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createEnrollmentJson(courseId, studentId)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("pending_payment"))
                .andExpect(jsonPath("$.courseId").value(courseId.toString()))
                .andExpect(jsonPath("$.studentId").value(studentId.toString()))
                .andExpect(jsonPath("$.activatedAt").doesNotExist());
    }

    @Test
    void enrollingNonStudentRoleReturnsBadRequest() throws Exception {
        MockHttpSession adminSession = loginAsAdmin("admin-enroll-teacher@example.com");
        UUID courseId = persistDraftCourse("enroll-non-student-course");
        UUID teacherId = persistUser("not-a-student@example.com", Role.TEACHER);

        mockMvc.perform(post("/api/v1/admin/enrollments")
                        .with(csrf())
                        .session(adminSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createEnrollmentJson(courseId, teacherId)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void duplicateActiveEnrollmentReturnsBadRequest() throws Exception {
        MockHttpSession adminSession = loginAsAdmin("admin-enroll-twice@example.com");
        UUID courseId = persistDraftCourse("enroll-twice-course");
        UUID studentId = persistUser("twice-enrolled-student@example.com", Role.STUDENT);

        mockMvc.perform(post("/api/v1/admin/enrollments")
                        .with(csrf())
                        .session(adminSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createEnrollmentJson(courseId, studentId)))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/v1/admin/enrollments")
                        .with(csrf())
                        .session(adminSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createEnrollmentJson(courseId, studentId)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void enrollingInUnknownCourseReturnsNotFound() throws Exception {
        MockHttpSession adminSession = loginAsAdmin("admin-enroll-unknown-course@example.com");
        UUID studentId = persistUser("student-for-unknown-course@example.com", Role.STUDENT);

        mockMvc.perform(post("/api/v1/admin/enrollments")
                        .with(csrf())
                        .session(adminSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createEnrollmentJson(UUID.randomUUID(), studentId)))
                .andExpect(status().isNotFound());
    }

    @Test
    void activateThenCancelTransitionsStatusAndRejectsFurtherActivation() throws Exception {
        MockHttpSession adminSession = loginAsAdmin("admin-activate@example.com");
        UUID courseId = persistDraftCourse("enroll-activate-course");
        UUID studentId = persistUser("activate-student@example.com", Role.STUDENT);

        mockMvc.perform(post("/api/v1/admin/enrollments")
                        .with(csrf())
                        .session(adminSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createEnrollmentJson(courseId, studentId)))
                .andExpect(status().isCreated());
        UUID enrollmentId = enrollmentRepository.findByCourseIdWithDetails(courseId).get(0).getId();

        mockMvc.perform(post("/api/v1/admin/enrollments/" + enrollmentId + "/activate")
                        .with(csrf())
                        .session(adminSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("active"))
                .andExpect(jsonPath("$.activatedAt").exists());

        mockMvc.perform(post("/api/v1/admin/enrollments/" + enrollmentId + "/activate")
                        .with(csrf())
                        .session(adminSession))
                .andExpect(status().isBadRequest());

        mockMvc.perform(post("/api/v1/admin/enrollments/" + enrollmentId + "/cancel")
                        .with(csrf())
                        .session(adminSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("cancelled"));

        mockMvc.perform(post("/api/v1/admin/enrollments/" + enrollmentId + "/activate")
                        .with(csrf())
                        .session(adminSession))
                .andExpect(status().isBadRequest());
    }

    @Test
    void cancelledEnrollmentAllowsReEnrollment() throws Exception {
        MockHttpSession adminSession = loginAsAdmin("admin-reenroll@example.com");
        UUID courseId = persistDraftCourse("enroll-reenroll-course");
        UUID studentId = persistUser("reenroll-student@example.com", Role.STUDENT);

        mockMvc.perform(post("/api/v1/admin/enrollments")
                        .with(csrf())
                        .session(adminSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createEnrollmentJson(courseId, studentId)))
                .andExpect(status().isCreated());
        UUID enrollmentId = enrollmentRepository.findByCourseIdWithDetails(courseId).get(0).getId();

        mockMvc.perform(post("/api/v1/admin/enrollments/" + enrollmentId + "/cancel")
                        .with(csrf())
                        .session(adminSession))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/v1/admin/enrollments")
                        .with(csrf())
                        .session(adminSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createEnrollmentJson(courseId, studentId)))
                .andExpect(status().isCreated());
    }

    @Test
    void listFiltersByCourseAndStudent() throws Exception {
        MockHttpSession adminSession = loginAsAdmin("admin-list-enrollments@example.com");
        UUID courseA = persistDraftCourse("enroll-list-course-a");
        UUID courseB = persistDraftCourse("enroll-list-course-b");
        UUID studentA = persistUser("list-student-a@example.com", Role.STUDENT);
        UUID studentB = persistUser("list-student-b@example.com", Role.STUDENT);

        mockMvc.perform(post("/api/v1/admin/enrollments")
                        .with(csrf())
                        .session(adminSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createEnrollmentJson(courseA, studentA)))
                .andExpect(status().isCreated());
        mockMvc.perform(post("/api/v1/admin/enrollments")
                        .with(csrf())
                        .session(adminSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createEnrollmentJson(courseB, studentB)))
                .andExpect(status().isCreated());

        mockMvc.perform(get("/api/v1/admin/enrollments").param("courseId", courseA.toString()).session(adminSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].studentId").value(studentA.toString()));

        mockMvc.perform(get("/api/v1/admin/enrollments").param("studentId", studentB.toString()).session(adminSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].courseId").value(courseB.toString()));
    }

    @Test
    void nonAdminRoleIsRejected() throws Exception {
        User student = userRepository.save(TestUsers.build("student-trying-enroll@example.com",
                passwordEncoder.encode("correct-password"), Role.STUDENT, UserStatus.ACTIVE));
        MvcResult loginResult = mockMvc.perform(post("/api/v1/auth/login")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"student-trying-enroll@example.com","password":"correct-password"}
                                """))
                .andExpect(status().isNoContent())
                .andReturn();
        MockHttpSession studentSession = (MockHttpSession) loginResult.getRequest().getSession(false);

        mockMvc.perform(get("/api/v1/admin/enrollments").session(studentSession))
                .andExpect(status().isForbidden());
    }
}
