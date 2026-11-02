package com.learningplatform.backend.me;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;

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
import com.learningplatform.backend.security.User;
import com.learningplatform.backend.security.UserRepository;
import com.learningplatform.backend.security.UserStatus;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
@Transactional
class MeControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private User persistUser(String email) {
        User user = new User();
        user.setEmail(email);
        user.setPasswordHash(passwordEncoder.encode("correct-password"));
        user.setFullName("Test User");
        user.setRole(Role.STUDENT);
        user.setStatus(UserStatus.ACTIVE);
        user.setLocale("en");
        user.setCreatedAt(Instant.now());
        user.setUpdatedAt(Instant.now());
        return userRepository.save(user);
    }

    private MockHttpSession loginAs(String email) throws Exception {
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
    void getCurrentUserWithoutSessionIsUnauthorized() throws Exception {
        mockMvc.perform(get("/api/v1/me"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void getCurrentUserReturnsAuthenticatedUsersProfile() throws Exception {
        User user = persistUser("me@example.com");
        MockHttpSession session = loginAs("me@example.com");

        mockMvc.perform(get("/api/v1/me").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(user.getId().toString()))
                .andExpect(jsonPath("$.email").value("me@example.com"))
                .andExpect(jsonPath("$.role").value(Role.STUDENT))
                .andExpect(jsonPath("$.locale").value("en"));
    }

    @Test
    void updatePreferencesChangesLocaleAndIsReflectedImmediately() throws Exception {
        persistUser("preferences@example.com");
        MockHttpSession session = loginAs("preferences@example.com");

        mockMvc.perform(patch("/api/v1/me/preferences")
                        .with(csrf())
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"locale":"de"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.locale").value("de"));

        mockMvc.perform(get("/api/v1/me").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.locale").value("de"));
    }

    @Test
    void updatePreferencesTwiceInSameSessionDoesNotFailOptimisticLocking() throws Exception {
        persistUser("twice@example.com");
        MockHttpSession session = loginAs("twice@example.com");

        mockMvc.perform(patch("/api/v1/me/preferences")
                        .with(csrf())
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"locale":"ar"}
                                """))
                .andExpect(status().isOk());

        mockMvc.perform(patch("/api/v1/me/preferences")
                        .with(csrf())
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"locale":"de"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.locale").value("de"));
    }

    @Test
    void updatePreferencesWithInvalidLocaleReturnsBadRequest() throws Exception {
        persistUser("invalid-locale@example.com");
        MockHttpSession session = loginAs("invalid-locale@example.com");

        mockMvc.perform(patch("/api/v1/me/preferences")
                        .with(csrf())
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"locale":"fr"}
                                """))
                .andExpect(status().isBadRequest());
    }
}
