package com.learningplatform.backend.admin;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import tools.jackson.databind.ObjectMapper;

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
class AdminUserControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private ObjectMapper objectMapper;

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

    private String createUserBody(String email, String role) {
        return """
                {"email":"%s","fullName":"New Person","role":"%s","locale":"en"}
                """.formatted(email, role);
    }

    @Test
    void createUserPersistsPendingAccountWithGivenRole() throws Exception {
        MockHttpSession adminSession = loginAsAdmin("admin-create@example.com");

        mockMvc.perform(post("/api/v1/admin/users")
                        .with(csrf())
                        .session(adminSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createUserBody("new-teacher@example.com", Role.TEACHER)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.user.email").value("new-teacher@example.com"))
                .andExpect(jsonPath("$.user.role").value(Role.TEACHER))
                .andExpect(jsonPath("$.user.status").value(UserStatus.PENDING))
                .andExpect(jsonPath("$.activationToken").isString());
    }

    @Test
    void createdUsersActivationTokenActuallyActivatesTheAccount() throws Exception {
        MockHttpSession adminSession = loginAsAdmin("admin-create-activate@example.com");

        MvcResult createResult = mockMvc.perform(post("/api/v1/admin/users")
                        .with(csrf())
                        .session(adminSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createUserBody("activatable@example.com", Role.STUDENT)))
                .andExpect(status().isCreated())
                .andReturn();
        String activationToken = objectMapper.readTree(createResult.getResponse().getContentAsString())
                .get("activationToken").asText();

        mockMvc.perform(post("/api/v1/auth/activate")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"token":"%s"}
                                """.formatted(activationToken)))
                .andExpect(status().isNoContent());

        assertThat(userRepository.findByEmail("activatable@example.com").orElseThrow().getStatus())
                .isEqualTo(UserStatus.ACTIVE);
    }

    @Test
    void createUserWithDuplicateEmailReturnsBadRequest() throws Exception {
        MockHttpSession adminSession = loginAsAdmin("admin-dup@example.com");
        userRepository.save(TestUsers.build("already-exists@example.com", "hashed-password", Role.STUDENT,
                UserStatus.ACTIVE));

        mockMvc.perform(post("/api/v1/admin/users")
                        .with(csrf())
                        .session(adminSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createUserBody("already-exists@example.com", Role.STUDENT)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void createUserWithInvalidRoleReturnsBadRequest() throws Exception {
        MockHttpSession adminSession = loginAsAdmin("admin-invalid-role@example.com");

        mockMvc.perform(post("/api/v1/admin/users")
                        .with(csrf())
                        .session(adminSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createUserBody("someone@example.com", "superuser")))
                .andExpect(status().isBadRequest());
    }

    @Test
    void getListAndUpdateUserRoundTrips() throws Exception {
        MockHttpSession adminSession = loginAsAdmin("admin-crud@example.com");

        mockMvc.perform(post("/api/v1/admin/users")
                        .with(csrf())
                        .session(adminSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createUserBody("crud-target@example.com", Role.STUDENT)))
                .andExpect(status().isCreated());
        String id = userRepository.findByEmail("crud-target@example.com").orElseThrow().getId().toString();

        mockMvc.perform(get("/api/v1/admin/users/" + id).session(adminSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("crud-target@example.com"));

        mockMvc.perform(get("/api/v1/admin/users").session(adminSession).param("role", Role.STUDENT))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.email == 'crud-target@example.com')]").exists());

        mockMvc.perform(patch("/api/v1/admin/users/" + id)
                        .with(csrf())
                        .session(adminSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"fullName":"Renamed Person","role":"%s","locale":"de"}
                                """.formatted(Role.STUDENT)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fullName").value("Renamed Person"))
                .andExpect(jsonPath("$.locale").value("de"));
    }

    @Test
    void suspendThenReactivateChangesStatus() throws Exception {
        MockHttpSession adminSession = loginAsAdmin("admin-suspend@example.com");

        mockMvc.perform(post("/api/v1/admin/users")
                        .with(csrf())
                        .session(adminSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createUserBody("suspend-target@example.com", Role.STUDENT)))
                .andExpect(status().isCreated());
        String id = userRepository.findByEmail("suspend-target@example.com").orElseThrow().getId().toString();

        // Can't reactivate straight from pending - must be activated first.
        mockMvc.perform(post("/api/v1/admin/users/" + id + "/reactivate").with(csrf()).session(adminSession))
                .andExpect(status().isBadRequest());

        mockMvc.perform(post("/api/v1/admin/users/" + id + "/suspend").with(csrf()).session(adminSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value(UserStatus.SUSPENDED));

        mockMvc.perform(post("/api/v1/admin/users/" + id + "/reactivate").with(csrf()).session(adminSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value(UserStatus.ACTIVE));
    }

    @Test
    void teacherAndStudentConvenienceRoutesFilterByRole() throws Exception {
        MockHttpSession adminSession = loginAsAdmin("admin-filtered@example.com");

        mockMvc.perform(post("/api/v1/admin/users")
                        .with(csrf())
                        .session(adminSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createUserBody("filtered-teacher@example.com", Role.TEACHER)))
                .andExpect(status().isCreated());
        mockMvc.perform(post("/api/v1/admin/users")
                        .with(csrf())
                        .session(adminSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createUserBody("filtered-student@example.com", Role.STUDENT)))
                .andExpect(status().isCreated());

        mockMvc.perform(get("/api/v1/admin/teachers").session(adminSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.email == 'filtered-teacher@example.com')]").exists())
                .andExpect(jsonPath("$[?(@.email == 'filtered-student@example.com')]").doesNotExist());

        mockMvc.perform(get("/api/v1/admin/students").session(adminSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.email == 'filtered-student@example.com')]").exists())
                .andExpect(jsonPath("$[?(@.email == 'filtered-teacher@example.com')]").doesNotExist());
    }

    @Test
    void adminRoutesRejectNonAdminRoles() throws Exception {
        userRepository.save(TestUsers.build("student-trying-admin@example.com",
                passwordEncoder.encode("correct-password"), Role.STUDENT, UserStatus.ACTIVE));
        MvcResult loginResult = mockMvc.perform(post("/api/v1/auth/login")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"student-trying-admin@example.com","password":"correct-password"}
                                """))
                .andExpect(status().isNoContent())
                .andReturn();
        MockHttpSession studentSession = (MockHttpSession) loginResult.getRequest().getSession(false);

        mockMvc.perform(get("/api/v1/admin/users").session(studentSession))
                .andExpect(status().isForbidden());
    }
}
