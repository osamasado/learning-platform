package com.learningplatform.backend.admin;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;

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
import com.learningplatform.backend.security.UserRepository;
import com.learningplatform.backend.security.UserStatus;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
@Transactional
class AdminNotificationTemplateControllerTest {

    private static final String URL = "/api/v1/admin/settings/notification-templates";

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

    private static String textJson(String subject, String body) {
        return """
                {"subject":"%s","body":"%s"}
                """.formatted(subject, body);
    }

    @Test
    void onlyAdminsMayUseTheTemplates() throws Exception {
        mockMvc.perform(get(URL)).andExpect(status().isUnauthorized());

        for (String role : List.of(Role.TEACHER, Role.STUDENT)) {
            MockHttpSession session = loginAs("templates-" + role + "@example.com", role);
            mockMvc.perform(get(URL).session(session)).andExpect(status().isForbidden());
            mockMvc.perform(put(URL + "/contact_message/en").with(csrf()).session(session)
                    .contentType(MediaType.APPLICATION_JSON).content(textJson("S", "B")))
                    .andExpect(status().isForbidden());
            mockMvc.perform(delete(URL + "/contact_message/en").with(csrf()).session(session))
                    .andExpect(status().isForbidden());
        }
    }

    @Test
    void listsEveryTypeInEveryLanguageWithItsPlaceholders() throws Exception {
        MockHttpSession admin = loginAs("templates-list@example.com", Role.ADMIN);

        mockMvc.perform(get(URL).session(admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(15))
                .andExpect(jsonPath("$[?(@.type=='trial_booking' && @.locale=='de')].custom").value(false))
                .andExpect(jsonPath("$[?(@.type=='lesson_reminder' && @.locale=='en')].placeholders.length()")
                        .value(4))
                .andExpect(jsonPath("$[?(@.type=='contact_message' && @.locale=='en')].defaultSubject")
                        .value("New contact message from {{fullName}}"));
    }

    @Test
    void savesACustomTextAndResetsItAgain() throws Exception {
        MockHttpSession admin = loginAs("templates-save@example.com", Role.ADMIN);

        mockMvc.perform(put(URL + "/contact_message/de").with(csrf()).session(admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(textJson("Neue Nachricht von {{fullName}}", "{{message}}")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.custom").value(true))
                .andExpect(jsonPath("$.subject").value("Neue Nachricht von {{fullName}}"));

        mockMvc.perform(get(URL).session(admin))
                .andExpect(jsonPath("$[?(@.type=='contact_message' && @.locale=='de')].custom").value(true))
                .andExpect(jsonPath("$[?(@.type=='contact_message' && @.locale=='en')].custom").value(false));

        mockMvc.perform(delete(URL + "/contact_message/de").with(csrf()).session(admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.custom").value(false))
                .andExpect(jsonPath("$.subject").value("New contact message from {{fullName}}"));
    }

    @Test
    void rejectsUnknownPlaceholdersBlankTextsUnknownLanguagesAndTypes() throws Exception {
        MockHttpSession admin = loginAs("templates-invalid@example.com", Role.ADMIN);

        mockMvc.perform(put(URL + "/contact_message/en").with(csrf()).session(admin)
                        .contentType(MediaType.APPLICATION_JSON).content(textJson("Hi", "Secret: {{password}}")))
                .andExpect(status().isBadRequest());
        mockMvc.perform(put(URL + "/contact_message/en").with(csrf()).session(admin)
                        .contentType(MediaType.APPLICATION_JSON).content(textJson("", "Body")))
                .andExpect(status().isBadRequest());
        mockMvc.perform(put(URL + "/contact_message/fr").with(csrf()).session(admin)
                        .contentType(MediaType.APPLICATION_JSON).content(textJson("S", "B")))
                .andExpect(status().isBadRequest());
        mockMvc.perform(put(URL + "/nope/en").with(csrf()).session(admin)
                        .contentType(MediaType.APPLICATION_JSON).content(textJson("S", "B")))
                .andExpect(status().isNotFound());
    }

    @Test
    void changingATemplateRequiresACsrfToken() throws Exception {
        MockHttpSession admin = loginAs("templates-csrf@example.com", Role.ADMIN);

        mockMvc.perform(put(URL + "/contact_message/en").session(admin).contentType(MediaType.APPLICATION_JSON)
                        .content(textJson("S", "B")))
                .andExpect(status().isForbidden());
    }
}
