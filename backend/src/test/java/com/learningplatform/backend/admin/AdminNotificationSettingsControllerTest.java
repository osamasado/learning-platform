package com.learningplatform.backend.admin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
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
import org.springframework.mail.MailSendException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import com.learningplatform.backend.TestcontainersConfiguration;
import com.learningplatform.backend.notification.MailSenderFactory;
import com.learningplatform.backend.security.Role;
import com.learningplatform.backend.security.TestUsers;
import com.learningplatform.backend.security.UserRepository;
import com.learningplatform.backend.security.UserStatus;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
@Transactional
class AdminNotificationSettingsControllerTest {

    private static final String URL = "/api/v1/admin/settings/notifications";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @MockitoBean
    private MailSenderFactory mailSenderFactory;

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

    private static String settingsJson(String sender, int maxAttempts, String host, String from, String password) {
        return """
                {"sender":"%s","workerEnabled":true,"maxAttempts":%d,"staffAddress":"staff@school.test",
                 "fromAddress":"%s","fromName":"School",
                 "smtp":{"host":"%s","port":587,"username":"mailer","password":%s,"clearPassword":false,
                         "auth":true,"startTls":true},
                 "typeEnabled":{"trial_booking":true,"lesson_reminder":false}}
                """.formatted(sender, maxAttempts, from, host, password == null ? "null" : "\"" + password + "\"");
    }

    @Test
    void onlyAdminsMayReadChangeOrTestTheSettings() throws Exception {
        mockMvc.perform(get(URL)).andExpect(status().isUnauthorized());

        for (String role : List.of(Role.TEACHER, Role.STUDENT)) {
            MockHttpSession session = loginAs("settings-" + role + "@example.com", role);
            mockMvc.perform(get(URL).session(session)).andExpect(status().isForbidden());
            mockMvc.perform(put(URL).with(csrf()).session(session).contentType(MediaType.APPLICATION_JSON)
                    .content(settingsJson("log", 5, "", "", null))).andExpect(status().isForbidden());
            mockMvc.perform(post(URL + "/test-email").with(csrf()).session(session)
                    .contentType(MediaType.APPLICATION_JSON).content("{\"to\":\"a@example.com\"}"))
                    .andExpect(status().isForbidden());
        }
    }

    @Test
    void adminReadsTheDefaultsWithEveryNotificationType() throws Exception {
        MockHttpSession admin = loginAs("settings-read@example.com", Role.ADMIN);

        mockMvc.perform(get(URL).session(admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sender").value("log"))
                .andExpect(jsonPath("$.maxAttempts").value(5))
                .andExpect(jsonPath("$.encryptionConfigured").value(true))
                .andExpect(jsonPath("$.smtp.passwordSet").value(false))
                .andExpect(jsonPath("$.types.length()").value(5))
                .andExpect(jsonPath("$.deliveryBlockedReason").doesNotExist());
    }

    @Test
    void theSavedPasswordIsNeverReturned() throws Exception {
        MockHttpSession admin = loginAs("settings-save@example.com", Role.ADMIN);

        String response = mockMvc.perform(put(URL).with(csrf()).session(admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(settingsJson("smtp", 7, "smtp.school.test", "noreply@school.test", "pw-123")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sender").value("smtp"))
                .andExpect(jsonPath("$.smtp.passwordSet").value(true))
                .andExpect(jsonPath("$.smtp.password").doesNotExist())
                .andReturn().getResponse().getContentAsString();
        assertThat(response).doesNotContain("pw-123");

        String reread = mockMvc.perform(get(URL).session(admin)).andExpect(status().isOk())
                .andExpect(jsonPath("$.smtp.host").value("smtp.school.test"))
                .andExpect(jsonPath("$.smtp.passwordSet").value(true))
                .andReturn().getResponse().getContentAsString();
        assertThat(reread).doesNotContain("pw-123");
    }

    @Test
    void invalidSettingsAreRejected() throws Exception {
        MockHttpSession admin = loginAs("settings-invalid@example.com", Role.ADMIN);

        for (String body : List.of(
                settingsJson("carrier-pigeon", 5, "", "", null),
                settingsJson("log", 0, "", "", null),
                settingsJson("log", 21, "", "", null),
                settingsJson("log", 5, "", "not-an-email", null),
                "{}")) {
            mockMvc.perform(put(URL).with(csrf()).session(admin).contentType(MediaType.APPLICATION_JSON).content(body))
                    .andExpect(status().isBadRequest());
        }
    }

    @Test
    void changingSettingsRequiresACsrfToken() throws Exception {
        MockHttpSession admin = loginAs("settings-csrf@example.com", Role.ADMIN);

        mockMvc.perform(put(URL).session(admin).contentType(MediaType.APPLICATION_JSON)
                        .content(settingsJson("log", 5, "", "", null)))
                .andExpect(status().isForbidden());
    }

    @Test
    void testEmailExplainsWhenTheServerIsNotConfigured() throws Exception {
        MockHttpSession admin = loginAs("settings-test-missing@example.com", Role.ADMIN);

        mockMvc.perform(post(URL + "/test-email").with(csrf()).session(admin)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"to\":\"me@example.com\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void testEmailReportsSuccessAndFailureOfTheRealSend() throws Exception {
        MockHttpSession admin = loginAs("settings-test-send@example.com", Role.ADMIN);
        mockMvc.perform(put(URL).with(csrf()).session(admin).contentType(MediaType.APPLICATION_JSON)
                        .content(settingsJson("smtp", 5, "smtp.school.test", "noreply@school.test", "pw-123")))
                .andExpect(status().isOk());
        JavaMailSender mailSender = mock(JavaMailSender.class);
        when(mailSenderFactory.create(any(), any())).thenReturn(mailSender);

        mockMvc.perform(post(URL + "/test-email").with(csrf()).session(admin)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"to\":\"me@example.com\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ok").value(true));
        verify(mailSender).send(any(SimpleMailMessage.class));

        doThrow(new MailSendException("Mail server connection failed")).when(mailSender)
                .send(any(SimpleMailMessage.class));
        mockMvc.perform(post(URL + "/test-email").with(csrf()).session(admin)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"to\":\"me@example.com\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ok").value(false))
                .andExpect(jsonPath("$.message").value("Mail server connection failed"));
    }

    @Test
    void testEmailNeedsAValidAddress() throws Exception {
        MockHttpSession admin = loginAs("settings-test-address@example.com", Role.ADMIN);

        mockMvc.perform(post(URL + "/test-email").with(csrf()).session(admin)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"to\":\"nope\"}"))
                .andExpect(status().isBadRequest());
    }
}
