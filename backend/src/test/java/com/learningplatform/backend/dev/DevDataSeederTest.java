package com.learningplatform.backend.dev;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import com.learningplatform.backend.TestcontainersConfiguration;
import com.learningplatform.backend.assignment.AssignmentRepository;
import com.learningplatform.backend.course.CourseRepository;
import com.learningplatform.backend.enrollment.EnrollmentRepository;
import com.learningplatform.backend.security.UserRepository;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
@Transactional
@TestPropertySource(properties = "app.dev-seed.password=seed-test-password")
class DevDataSeederTest {

    @Autowired
    private DevDataSeeder seeder;
    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private UserRepository userRepository;
    @Autowired
    private CourseRepository courseRepository;
    @Autowired
    private EnrollmentRepository enrollmentRepository;
    @Autowired
    private AssignmentRepository assignmentRepository;

    private MockHttpSession login(String email) throws Exception {
        var result = mockMvc.perform(post("/api/v1/auth/login").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"" + email + "\",\"password\":\"seed-test-password\"}"))
                .andExpect(status().isNoContent()).andReturn();
        return (MockHttpSession) result.getRequest().getSession(false);
    }

    @Test
    void seedingCreatesAccountsForEveryRoleAndIsIdempotent() {
        seeder.seed();
        seeder.seed(); // second run must not duplicate or fail

        assertThat(userRepository.findByEmail(DevDataSeeder.ADMIN_EMAIL)).get().extracting("role").isEqualTo("admin");
        assertThat(userRepository.findByEmail(DevDataSeeder.TEACHER_EMAIL)).get().extracting("role")
                .isEqualTo("teacher");
        assertThat(userRepository.findByEmail(DevDataSeeder.STUDENT_EMAIL)).get().extracting("role")
                .isEqualTo("student");
        assertThat(userRepository.findByEmail(DevDataSeeder.STUDENT2_EMAIL)).isPresent();
        assertThat(courseRepository.findAll().stream().filter(c -> DevDataSeeder.COURSE_SLUG.equals(c.getSlug())))
                .hasSize(1);
        assertThat(enrollmentRepository.findAll().stream()
                .filter(e -> DevDataSeeder.COURSE_SLUG.equals(e.getCourse().getSlug()))).hasSize(2);
        assertThat(assignmentRepository.findAll().stream()
                .filter(a -> "Greetings quiz".equals(a.getTitle()))).hasSize(1);
    }

    @Test
    void theSeededStudentCanLogInSeeTheCourseAndIsGatedByTheRequiredQuiz() throws Exception {
        seeder.seed();
        MockHttpSession student = login(DevDataSeeder.STUDENT_EMAIL);

        String body = mockMvc.perform(get("/api/v1/student/courses").session(student))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].title").value("German A1 (dev sample)"))
                .andExpect(jsonPath("$[0].totalLessons").value(3))
                .andExpect(jsonPath("$[0].nextLesson.title").value("Greetings"))
                .andReturn().getResponse().getContentAsString();
        String courseId = com.jayway.jsonpath.JsonPath.read(body, "$[0].courseId");

        mockMvc.perform(get("/api/v1/student/courses/" + courseId + "/progress").session(student))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.lessons[0].locked").value(false))
                .andExpect(jsonPath("$.lessons[1].locked").value(true))
                .andExpect(jsonPath("$.assignments", hasSize(1)))
                .andExpect(jsonPath("$.assignments[0].requiredToUnlock").value(true))
                .andExpect(jsonPath("$.assignments[0].status").value("not_started"));
    }

    @Test
    void theSeededTeacherIsAssignedToTheCourseAndTheAdminCanLogIn() throws Exception {
        seeder.seed();
        MockHttpSession teacher = login(DevDataSeeder.TEACHER_EMAIL);

        mockMvc.perform(get("/api/v1/teacher/dashboard").session(teacher))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.courses", hasSize(1)))
                .andExpect(jsonPath("$.courses[0].activeStudents").value(2));
        login(DevDataSeeder.ADMIN_EMAIL);
    }

    @Test
    void theSeederRefusesToRunWithTheProdProfileOrWithoutAPassword() {
        MockEnvironment prod = new MockEnvironment().withProperty("app.dev-seed.password", "x");
        prod.setActiveProfiles("prod");
        assertThatThrownBy(() -> new DevDataSeeder(null, null, null, null, null, null, null, null, null, prod).seed())
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("prod");

        MockEnvironment noPassword = new MockEnvironment();
        assertThatThrownBy(
                () -> new DevDataSeeder(null, null, null, null, null, null, null, null, null, noPassword).seed())
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("password");
    }
}
