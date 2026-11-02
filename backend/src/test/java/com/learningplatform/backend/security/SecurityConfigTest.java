package com.learningplatform.backend.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;

import com.learningplatform.backend.TestcontainersConfiguration;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class SecurityConfigTest {

    @Autowired
    private MockMvc mockMvc;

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
}
