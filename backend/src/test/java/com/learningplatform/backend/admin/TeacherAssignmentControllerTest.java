package com.learningplatform.backend.admin;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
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
import com.learningplatform.backend.security.Role;
import com.learningplatform.backend.security.TestUsers;
import com.learningplatform.backend.security.User;
import com.learningplatform.backend.security.UserRepository;
import com.learningplatform.backend.security.UserStatus;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
@Transactional
class TeacherAssignmentControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private CourseRepository courseRepository;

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

    @Test
    void assignThenListThenUnassignTeacher() throws Exception {
        MockHttpSession adminSession = loginAsAdmin("admin-assign@example.com");
        UUID courseId = persistDraftCourse("assign-flow-course");
        UUID teacherId = persistUser("assignable-teacher@example.com", Role.TEACHER);

        mockMvc.perform(post("/api/v1/admin/courses/" + courseId + "/teachers")
                        .with(csrf())
                        .session(adminSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"teacherId":"%s"}
                                """.formatted(teacherId)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.email").value("assignable-teacher@example.com"));

        mockMvc.perform(get("/api/v1/admin/courses/" + courseId + "/teachers").session(adminSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].email").value("assignable-teacher@example.com"));

        mockMvc.perform(delete("/api/v1/admin/courses/" + courseId + "/teachers/" + teacherId)
                        .with(csrf())
                        .session(adminSession))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/v1/admin/courses/" + courseId + "/teachers").session(adminSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isEmpty());
    }

    @Test
    void assigningNonTeacherRoleReturnsBadRequest() throws Exception {
        MockHttpSession adminSession = loginAsAdmin("admin-assign-student@example.com");
        UUID courseId = persistDraftCourse("assign-non-teacher-course");
        UUID studentId = persistUser("not-a-teacher@example.com", Role.STUDENT);

        mockMvc.perform(post("/api/v1/admin/courses/" + courseId + "/teachers")
                        .with(csrf())
                        .session(adminSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"teacherId":"%s"}
                                """.formatted(studentId)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void assigningSameTeacherTwiceReturnsBadRequest() throws Exception {
        MockHttpSession adminSession = loginAsAdmin("admin-assign-twice@example.com");
        UUID courseId = persistDraftCourse("assign-twice-course");
        UUID teacherId = persistUser("twice-assigned-teacher@example.com", Role.TEACHER);

        mockMvc.perform(post("/api/v1/admin/courses/" + courseId + "/teachers")
                        .with(csrf())
                        .session(adminSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"teacherId":"%s"}
                                """.formatted(teacherId)))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/v1/admin/courses/" + courseId + "/teachers")
                        .with(csrf())
                        .session(adminSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"teacherId":"%s"}
                                """.formatted(teacherId)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void assigningToUnknownCourseReturnsNotFound() throws Exception {
        MockHttpSession adminSession = loginAsAdmin("admin-unknown-course@example.com");
        UUID teacherId = persistUser("teacher-for-unknown-course@example.com", Role.TEACHER);

        mockMvc.perform(post("/api/v1/admin/courses/" + UUID.randomUUID() + "/teachers")
                        .with(csrf())
                        .session(adminSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"teacherId":"%s"}
                                """.formatted(teacherId)))
                .andExpect(status().isNotFound());
    }

    @Test
    void nonAdminRoleIsRejected() throws Exception {
        User student = userRepository.save(TestUsers.build("student-trying-assign@example.com",
                passwordEncoder.encode("correct-password"), Role.STUDENT, UserStatus.ACTIVE));
        MvcResult loginResult = mockMvc.perform(post("/api/v1/auth/login")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"student-trying-assign@example.com","password":"correct-password"}
                                """))
                .andExpect(status().isNoContent())
                .andReturn();
        MockHttpSession studentSession = (MockHttpSession) loginResult.getRequest().getSession(false);
        UUID courseId = persistDraftCourse("student-cannot-assign-course");

        mockMvc.perform(get("/api/v1/admin/courses/" + courseId + "/teachers").session(studentSession))
                .andExpect(status().isForbidden());
    }
}
