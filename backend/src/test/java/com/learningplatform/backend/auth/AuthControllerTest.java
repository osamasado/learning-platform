package com.learningplatform.backend.auth;

import static org.assertj.core.api.Assertions.assertThat;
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
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import com.learningplatform.backend.TestcontainersConfiguration;
import com.learningplatform.backend.security.Role;
import com.learningplatform.backend.security.TestUsers;
import com.learningplatform.backend.security.User;
import com.learningplatform.backend.security.UserRepository;
import com.learningplatform.backend.security.UserStatus;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
@Transactional
class AuthControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private ActivationService activationService;

    @Autowired
    private PasswordResetService passwordResetService;

    private User persistUser(String email, String rawPassword, String role, String status) {
        return userRepository.save(TestUsers.build(email, passwordEncoder.encode(rawPassword), role, status));
    }

    private String loginBody(String email, String password) {
        return """
                {"email":"%s","password":"%s"}
                """.formatted(email, password);
    }

    @Test
    void loginWithCorrectCredentialsEstablishesSession() throws Exception {
        persistUser("student@example.com", "correct-password", Role.STUDENT, UserStatus.ACTIVE);

        MvcResult loginResult = mockMvc.perform(post("/api/v1/auth/login")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loginBody("student@example.com", "correct-password")))
                .andExpect(status().isNoContent())
                .andReturn();

        MockHttpSession session = (MockHttpSession) loginResult.getRequest().getSession(false);
        assertThat(session).isNotNull();

        // Not a 401 - the request was authenticated, it's just hitting a route nothing maps to yet.
        mockMvc.perform(get("/api/v1/does-not-exist-yet").session(session))
                .andExpect(status().isNotFound());
    }

    @Test
    void loginWithWrongPasswordReturnsUnauthorized() throws Exception {
        persistUser("wrong-password@example.com", "correct-password", Role.STUDENT, UserStatus.ACTIVE);

        mockMvc.perform(post("/api/v1/auth/login")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loginBody("wrong-password@example.com", "not-the-password")))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.title").value("Authentication failed"));
    }

    @Test
    void loginWithUnknownEmailReturnsSameUnauthorizedResponseAsWrongPassword() throws Exception {
        mockMvc.perform(post("/api/v1/auth/login")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loginBody("does-not-exist@example.com", "whatever")))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.title").value("Authentication failed"));
    }

    @Test
    void loginWithPendingAccountReturnsForbidden() throws Exception {
        persistUser("pending@example.com", "correct-password", Role.STUDENT, UserStatus.PENDING);

        mockMvc.perform(post("/api/v1/auth/login")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loginBody("pending@example.com", "correct-password")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.title").value("Account pending activation"));
    }

    @Test
    void loginWithSuspendedAccountReturnsForbidden() throws Exception {
        persistUser("suspended@example.com", "correct-password", Role.STUDENT, UserStatus.SUSPENDED);

        mockMvc.perform(post("/api/v1/auth/login")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loginBody("suspended@example.com", "correct-password")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.title").value("Account suspended"));
    }

    @Test
    void repeatedFailedLoginsAreRateLimited() throws Exception {
        persistUser("ratelimited@example.com", "correct-password", Role.STUDENT, UserStatus.ACTIVE);

        for (int attempt = 0; attempt < 5; attempt++) {
            mockMvc.perform(post("/api/v1/auth/login")
                            .with(csrf())
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(loginBody("ratelimited@example.com", "wrong-password")))
                    .andExpect(status().isUnauthorized());
        }

        mockMvc.perform(post("/api/v1/auth/login")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loginBody("ratelimited@example.com", "correct-password")))
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.title").value("Too many attempts"));
    }

    @Test
    void loginWithoutCsrfTokenIsRejected() throws Exception {
        persistUser("no-csrf@example.com", "correct-password", Role.STUDENT, UserStatus.ACTIVE);

        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loginBody("no-csrf@example.com", "correct-password")))
                .andExpect(status().isForbidden());
    }

    // The GET /api/v1/auth/csrf endpoint added for #39 (which forces Spring Security's
    // deferred CSRF token to resolve and save the XSRF-TOKEN cookie, and the plain, non-XOR
    // CsrfTokenRequestHandler that lets a browser echo that cookie value back verbatim as an
    // X-XSRF-TOKEN header) is deliberately not covered by a MockMvc test here: MockMvc's
    // `.with(csrf())` test support fabricates its own default-named token independently of
    // the app's actually-configured CsrfTokenRepository/handler, which both makes it
    // unsuitable for reproducing the real cookie/header round trip and, empirically, leaves
    // state that makes a real `GET /auth/csrf` request order-dependent and flaky within the
    // same test class. This was instead verified directly against the running application via
    // curl and a full browser login - see Documentation/tasks/18-admin-teacher-ui-shell.md.

    @Test
    void activateWithValidTokenThenLoginSucceeds() throws Exception {
        User user = persistUser("activate-flow@example.com", "correct-password", Role.STUDENT,
                UserStatus.PENDING);
        String token = activationService.issueToken(user);

        mockMvc.perform(post("/api/v1/auth/activate")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"token":"%s"}
                                """.formatted(token)))
                .andExpect(status().isNoContent());

        mockMvc.perform(post("/api/v1/auth/login")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loginBody("activate-flow@example.com", "correct-password")))
                .andExpect(status().isNoContent());
    }

    @Test
    void activateWithInvalidTokenReturnsBadRequest() throws Exception {
        mockMvc.perform(post("/api/v1/auth/activate")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"token":"not-a-real-token"}
                                """))
                .andExpect(status().isBadRequest());
    }

    @Test
    void forgotPasswordReturnsSameResponseForKnownAndUnknownEmail() throws Exception {
        persistUser("has-account-forgot@example.com", "correct-password", Role.STUDENT, UserStatus.ACTIVE);

        mockMvc.perform(post("/api/v1/auth/password/forgot")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"has-account-forgot@example.com"}
                                """))
                .andExpect(status().isNoContent());

        mockMvc.perform(post("/api/v1/auth/password/forgot")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"no-such-account@example.com"}
                                """))
                .andExpect(status().isNoContent());
    }

    @Test
    void forgotPasswordIsRateLimited() throws Exception {
        for (int attempt = 0; attempt < 5; attempt++) {
            mockMvc.perform(post("/api/v1/auth/password/forgot")
                            .with(csrf())
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"email":"rate-limited-reset@example.com"}
                                    """))
                    .andExpect(status().isNoContent());
        }

        mockMvc.perform(post("/api/v1/auth/password/forgot")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"rate-limited-reset@example.com"}
                                """))
                .andExpect(status().isTooManyRequests());
    }

    @Test
    void resetPasswordWithValidTokenThenLoginWithNewPasswordSucceeds() throws Exception {
        persistUser("reset-flow@example.com", "old-password", Role.STUDENT, UserStatus.ACTIVE);
        String token = passwordResetService.requestReset("reset-flow@example.com");

        mockMvc.perform(post("/api/v1/auth/password/reset")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"token":"%s","newPassword":"brand-new-password"}
                                """.formatted(token)))
                .andExpect(status().isNoContent());

        mockMvc.perform(post("/api/v1/auth/login")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loginBody("reset-flow@example.com", "brand-new-password")))
                .andExpect(status().isNoContent());

        mockMvc.perform(post("/api/v1/auth/login")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loginBody("reset-flow@example.com", "old-password")))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void resetPasswordWithInvalidTokenReturnsBadRequest() throws Exception {
        mockMvc.perform(post("/api/v1/auth/password/reset")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"token":"not-a-real-token","newPassword":"brand-new-password"}
                                """))
                .andExpect(status().isBadRequest());
    }

    @Test
    void resetPasswordWithTooShortNewPasswordReturnsBadRequest() throws Exception {
        persistUser("short-password@example.com", "correct-password", Role.STUDENT, UserStatus.ACTIVE);
        String token = passwordResetService.requestReset("short-password@example.com");

        mockMvc.perform(post("/api/v1/auth/password/reset")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"token":"%s","newPassword":"short"}
                                """.formatted(token)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void logoutInvalidatesTheSession() throws Exception {
        persistUser("logout@example.com", "correct-password", Role.STUDENT, UserStatus.ACTIVE);

        MvcResult loginResult = mockMvc.perform(post("/api/v1/auth/login")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loginBody("logout@example.com", "correct-password")))
                .andExpect(status().isNoContent())
                .andReturn();
        MockHttpSession session = (MockHttpSession) loginResult.getRequest().getSession(false);

        mockMvc.perform(post("/api/v1/auth/logout").with(csrf()).session(session))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/v1/admin/does-not-exist-yet").session(session))
                .andExpect(status().isUnauthorized());
    }
}
