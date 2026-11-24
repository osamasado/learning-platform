package com.learningplatform.backend.admin;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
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
import com.learningplatform.backend.security.Role;
import com.learningplatform.backend.security.TestUsers;
import com.learningplatform.backend.security.UserRepository;
import com.learningplatform.backend.security.UserStatus;
import com.learningplatform.backend.trial.TrialBooking;
import com.learningplatform.backend.trial.TrialBookingRepository;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
@Transactional
class AdminTrialBookingControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private CourseRepository courseRepository;

    @Autowired
    private TrialBookingRepository trialBookingRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private MockHttpSession loginAs(String email, String role) throws Exception {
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

    private TrialBooking persistBooking(Course course, String email, String status, Instant createdAt) {
        TrialBooking booking = new TrialBooking();
        booking.setCourse(course);
        booking.setFullName("Test Visitor");
        booking.setEmail(email);
        booking.setMessage("Hello");
        booking.setStatus(status);
        booking.setCreatedAt(createdAt);
        return trialBookingRepository.save(booking);
    }

    private String statusJson(String status) {
        return """
                {"status":"%s"}
                """.formatted(status);
    }

    @Test
    void anonymousRequestIsRejected() throws Exception {
        mockMvc.perform(get("/api/v1/admin/trial-bookings"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void teacherAndStudentCannotListOrChangeTrialBookings() throws Exception {
        Course course = persistCourse("trial-authz-course");
        TrialBooking booking = persistBooking(course, "authz@example.com", "new", Instant.now());

        for (String role : List.of(Role.TEACHER, Role.STUDENT)) {
            MockHttpSession session = loginAs("trial-authz-" + role + "@example.com", role);
            mockMvc.perform(get("/api/v1/admin/trial-bookings").session(session))
                    .andExpect(status().isForbidden());
            mockMvc.perform(patch("/api/v1/admin/trial-bookings/" + booking.getId())
                            .with(csrf())
                            .session(session)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(statusJson("contacted")))
                    .andExpect(status().isForbidden());
        }
    }

    @Test
    void adminListsBookingsNewestFirstWithCourseAndFiltersByStatus() throws Exception {
        MockHttpSession admin = loginAs("trial-list-admin@example.com", Role.ADMIN);
        Course course = persistCourse("trial-list-course");
        Instant now = Instant.now();
        persistBooking(course, "older@example.com", "contacted", now.minusSeconds(3600));
        persistBooking(course, "newer@example.com", "new", now.plusSeconds(3600));

        mockMvc.perform(get("/api/v1/admin/trial-bookings").session(admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].email").value("newer@example.com"))
                .andExpect(jsonPath("$[0].courseSlug").value("trial-list-course"));

        mockMvc.perform(get("/api/v1/admin/trial-bookings?status=contacted").session(admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.email == 'older@example.com')]").isNotEmpty())
                .andExpect(jsonPath("$[?(@.email == 'newer@example.com')]").isEmpty());
    }

    @Test
    void unknownStatusFilterIsRejected() throws Exception {
        MockHttpSession admin = loginAs("trial-filter-admin@example.com", Role.ADMIN);

        mockMvc.perform(get("/api/v1/admin/trial-bookings?status=bogus").session(admin))
                .andExpect(status().isBadRequest());
    }

    @Test
    void adminChangesStatusAndCanCorrectIt() throws Exception {
        MockHttpSession admin = loginAs("trial-update-admin@example.com", Role.ADMIN);
        TrialBooking booking = persistBooking(persistCourse("trial-update-course"), "update@example.com", "new",
                Instant.now());

        mockMvc.perform(patch("/api/v1/admin/trial-bookings/" + booking.getId())
                        .with(csrf())
                        .session(admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(statusJson("converted")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("converted"))
                .andExpect(jsonPath("$.courseSlug").value("trial-update-course"));

        mockMvc.perform(patch("/api/v1/admin/trial-bookings/" + booking.getId())
                        .with(csrf())
                        .session(admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(statusJson("new")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("new"));
    }

    @Test
    void invalidOrMissingStatusIsRejected() throws Exception {
        MockHttpSession admin = loginAs("trial-invalid-admin@example.com", Role.ADMIN);
        TrialBooking booking = persistBooking(persistCourse("trial-invalid-course"), "invalid@example.com", "new",
                Instant.now());

        for (String body : List.of(statusJson("bogus"), "{}", statusJson(""))) {
            mockMvc.perform(patch("/api/v1/admin/trial-bookings/" + booking.getId())
                            .with(csrf())
                            .session(admin)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(body))
                    .andExpect(status().isBadRequest());
        }
    }

    @Test
    void updatingUnknownBookingReturnsNotFound() throws Exception {
        MockHttpSession admin = loginAs("trial-missing-admin@example.com", Role.ADMIN);

        mockMvc.perform(patch("/api/v1/admin/trial-bookings/" + UUID.randomUUID())
                        .with(csrf())
                        .session(admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(statusJson("contacted")))
                .andExpect(status().isNotFound());
    }

    @Test
    void changingStatusRequiresCsrfToken() throws Exception {
        MockHttpSession admin = loginAs("trial-csrf-admin@example.com", Role.ADMIN);
        TrialBooking booking = persistBooking(persistCourse("trial-csrf-course"), "csrf@example.com", "new",
                Instant.now());

        mockMvc.perform(patch("/api/v1/admin/trial-bookings/" + booking.getId())
                        .session(admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(statusJson("contacted")))
                .andExpect(status().isForbidden());
    }
}
