package com.learningplatform.backend.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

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

import com.learningplatform.backend.TestcontainersConfiguration;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
@Transactional
class SecurityConfigTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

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

    @Test
    void publicEndpointIsAccessibleWithoutAuthentication() throws Exception {
        mockMvc.perform(get("/api/v1/public/courses"))
                .andExpect(status().isOk());
    }

    @Test
    void actuatorHealthIsAccessibleWithoutAuthentication() throws Exception {
        mockMvc.perform(get("/actuator/health"))
                .andExpect(status().isOk());
    }

    @Test
    void openApiDocumentIsAccessibleWithoutAuthentication() throws Exception {
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.openapi").exists())
                .andExpect(jsonPath("$.paths['/api/v1/public/courses']").exists());
    }

    @Test
    void swaggerUiIsAccessibleWithoutAuthentication() throws Exception {
        // Redirects to /swagger-ui/index.html; a 401 would mean the route is still guarded.
        mockMvc.perform(get("/swagger-ui.html"))
                .andExpect(status().is3xxRedirection());
        mockMvc.perform(get("/swagger-ui/index.html"))
                .andExpect(status().isOk());
    }

    @Test
    void protectedRouteRejectsAnonymousRequestWithProblemDetail() throws Exception {
        mockMvc.perform(get("/api/v1/admin/does-not-exist-yet"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.title").value("Authentication required"))
                .andExpect(jsonPath("$.status").value(401));
    }

    @Test
    void publicFormPostIsExemptFromCsrf() throws Exception {
        // Anonymous lead-capture forms carry no session cookie, so CSRF (which protects
        // against a cookie being replayed cross-site) doesn't apply; a missing/invalid
        // CSRF token here must not be what rejects the request.
        int status = mockMvc.perform(post("/api/v1/public/contact"))
                .andReturn().getResponse().getStatus();
        assertThat(status).isNotEqualTo(403);
    }

    @Test
    void stateChangingRequestOutsidePublicApiIsRejectedWithoutCsrfToken() throws Exception {
        mockMvc.perform(post("/api/v1/admin/does-not-exist-yet"))
                .andExpect(status().isForbidden());
    }

    @Test
    void adminRouteRejectsTeacherAndStudentRoles() throws Exception {
        MockHttpSession teacherSession = loginAs("teacher-vs-admin@example.com", Role.TEACHER);
        mockMvc.perform(get("/api/v1/admin/does-not-exist-yet").session(teacherSession))
                .andExpect(status().isForbidden());

        MockHttpSession studentSession = loginAs("student-vs-admin@example.com", Role.STUDENT);
        mockMvc.perform(get("/api/v1/admin/does-not-exist-yet").session(studentSession))
                .andExpect(status().isForbidden());
    }

    @Test
    void adminRouteAllowsAdminRoleThrough() throws Exception {
        MockHttpSession adminSession = loginAs("admin@example.com", Role.ADMIN);

        // Not a 403 - the admin role cleared the route guard, it's just hitting a route
        // nothing maps to yet.
        mockMvc.perform(get("/api/v1/admin/does-not-exist-yet").session(adminSession))
                .andExpect(status().isNotFound());
    }

    @Test
    void teacherRouteRejectsAdminAndStudentRoles() throws Exception {
        MockHttpSession adminSession = loginAs("admin-vs-teacher@example.com", Role.ADMIN);
        mockMvc.perform(get("/api/v1/teacher/does-not-exist-yet").session(adminSession))
                .andExpect(status().isForbidden());

        MockHttpSession studentSession = loginAs("student-vs-teacher@example.com", Role.STUDENT);
        mockMvc.perform(get("/api/v1/teacher/does-not-exist-yet").session(studentSession))
                .andExpect(status().isForbidden());
    }

    @Test
    void teacherRouteAllowsTeacherRoleThrough() throws Exception {
        MockHttpSession teacherSession = loginAs("teacher@example.com", Role.TEACHER);

        mockMvc.perform(get("/api/v1/teacher/does-not-exist-yet").session(teacherSession))
                .andExpect(status().isNotFound());
    }

    @Test
    void studentRouteRejectsAdminAndTeacherRoles() throws Exception {
        MockHttpSession adminSession = loginAs("admin-vs-student@example.com", Role.ADMIN);
        mockMvc.perform(get("/api/v1/student/does-not-exist-yet").session(adminSession))
                .andExpect(status().isForbidden());

        MockHttpSession teacherSession = loginAs("teacher-vs-student@example.com", Role.TEACHER);
        mockMvc.perform(get("/api/v1/student/does-not-exist-yet").session(teacherSession))
                .andExpect(status().isForbidden());
    }

    @Test
    void studentRouteAllowsStudentRoleThrough() throws Exception {
        MockHttpSession studentSession = loginAs("student@example.com", Role.STUDENT);

        mockMvc.perform(get("/api/v1/student/does-not-exist-yet").session(studentSession))
                .andExpect(status().isNotFound());
    }

    /**
     * Regression test for #39: CORS must be wired into the Spring Security filter chain
     * itself (not just the MVC {@code WebMvcConfigurer} layer), and preflight OPTIONS
     * requests must be permitted unauthenticated - otherwise a browser-based admin/teacher
     * UI can never get past a 401/403 on its very first cross-origin request, since the
     * browser discards the actual request when the preflight fails.
     */
    @Test
    void corsPreflightToAdminRouteIsPermittedWithCorsHeaders() throws Exception {
        mockMvc.perform(options("/api/v1/admin/does-not-exist-yet")
                        .header("Origin", "http://localhost:5173")
                        .header("Access-Control-Request-Method", "GET"))
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Origin", "http://localhost:5173"))
                .andExpect(header().string("Access-Control-Allow-Credentials", "true"));
    }
}
