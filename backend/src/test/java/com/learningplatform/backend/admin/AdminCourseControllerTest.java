package com.learningplatform.backend.admin;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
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
import com.learningplatform.backend.course.CourseRepository;
import com.learningplatform.backend.security.Role;
import com.learningplatform.backend.security.TestUsers;
import com.learningplatform.backend.security.UserRepository;
import com.learningplatform.backend.security.UserStatus;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
@Transactional
class AdminCourseControllerTest {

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

    private String createCourseBody(String slug, String status) {
        return """
                {"slug":"%s","status":"%s","level":"Beginner","language":"en","durationWeeks":6,
                 "syllabusHighlights":["Topic one","Topic two"],
                 "translations":[{"locale":"en","title":"Test Course","description":"A test course."}]}
                """.formatted(slug, status);
    }

    @Test
    void createCoursePersistsDraftCourseWithTranslation() throws Exception {
        MockHttpSession adminSession = loginAsAdmin("admin-create-course@example.com");

        mockMvc.perform(post("/api/v1/admin/courses")
                        .with(csrf())
                        .session(adminSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createCourseBody("new-draft-course", "draft")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.slug").value("new-draft-course"))
                .andExpect(jsonPath("$.status").value("draft"))
                .andExpect(jsonPath("$.translations[0].locale").value("en"))
                .andExpect(jsonPath("$.translations[0].title").value("Test Course"));
    }

    @Test
    void createCourseWithDuplicateSlugReturnsBadRequest() throws Exception {
        MockHttpSession adminSession = loginAsAdmin("admin-dup-course@example.com");

        mockMvc.perform(post("/api/v1/admin/courses")
                        .with(csrf())
                        .session(adminSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createCourseBody("german-a1", "draft")))
                .andExpect(status().isBadRequest());
    }

    @Test
    void createCourseWithInvalidSlugReturnsBadRequest() throws Exception {
        MockHttpSession adminSession = loginAsAdmin("admin-invalid-slug@example.com");

        mockMvc.perform(post("/api/v1/admin/courses")
                        .with(csrf())
                        .session(adminSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createCourseBody("Not A Valid Slug", "draft")))
                .andExpect(status().isBadRequest());
    }

    @Test
    void getAndListIncludeDraftCourses() throws Exception {
        MockHttpSession adminSession = loginAsAdmin("admin-list-course@example.com");

        mockMvc.perform(post("/api/v1/admin/courses")
                        .with(csrf())
                        .session(adminSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createCourseBody("listable-draft-course", "draft")))
                .andExpect(status().isCreated());
        String id = courseRepository.findBySlugAndStatus("listable-draft-course", "draft").orElseThrow().getId()
                .toString();

        mockMvc.perform(get("/api/v1/admin/courses/" + id).session(adminSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.slug").value("listable-draft-course"));

        mockMvc.perform(get("/api/v1/admin/courses").session(adminSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.slug == 'listable-draft-course')]").exists());
    }

    @Test
    void updateCourseReplacesTranslationsAndFields() throws Exception {
        MockHttpSession adminSession = loginAsAdmin("admin-update-course@example.com");

        mockMvc.perform(post("/api/v1/admin/courses")
                        .with(csrf())
                        .session(adminSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createCourseBody("updatable-course", "draft")))
                .andExpect(status().isCreated());
        String id = courseRepository.findBySlugAndStatus("updatable-course", "draft").orElseThrow().getId()
                .toString();

        mockMvc.perform(patch("/api/v1/admin/courses/" + id)
                        .with(csrf())
                        .session(adminSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"slug":"updatable-course","status":"published","level":"Advanced",
                                 "language":"en","durationWeeks":10,"syllabusHighlights":["Only topic"],
                                 "translations":[{"locale":"de","title":"Aktualisiert","description":"Neu."}]}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("published"))
                .andExpect(jsonPath("$.level").value("Advanced"))
                .andExpect(jsonPath("$.translations.length()").value(1))
                .andExpect(jsonPath("$.translations[0].locale").value("de"));
    }

    @Test
    void updateCourseKeepingExistingLocaleUpdatesItInPlace() throws Exception {
        MockHttpSession adminSession = loginAsAdmin("admin-update-same-locale@example.com");

        mockMvc.perform(post("/api/v1/admin/courses")
                        .with(csrf())
                        .session(adminSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createCourseBody("same-locale-course", "draft")))
                .andExpect(status().isCreated());
        String id = courseRepository.findBySlugAndStatus("same-locale-course", "draft").orElseThrow().getId()
                .toString();

        mockMvc.perform(patch("/api/v1/admin/courses/" + id)
                        .with(csrf())
                        .session(adminSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"slug":"same-locale-course","status":"draft","level":"Beginner",
                                 "language":"en","durationWeeks":6,"syllabusHighlights":[],
                                 "translations":[
                                  {"locale":"en","title":"Renamed","description":"Updated."},
                                  {"locale":"de","title":"Umbenannt","description":"Neu."}]}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.translations.length()").value(2))
                .andExpect(jsonPath("$.translations[?(@.locale == 'en')].title").value("Renamed"));
    }

    @Test
    void deleteDraftCourseSucceedsButPublishedCourseIsRejected() throws Exception {
        MockHttpSession adminSession = loginAsAdmin("admin-delete-course@example.com");

        mockMvc.perform(post("/api/v1/admin/courses")
                        .with(csrf())
                        .session(adminSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createCourseBody("deletable-draft-course", "draft")))
                .andExpect(status().isCreated());
        String draftId = courseRepository.findBySlugAndStatus("deletable-draft-course", "draft").orElseThrow()
                .getId().toString();

        mockMvc.perform(delete("/api/v1/admin/courses/" + draftId).with(csrf()).session(adminSession))
                .andExpect(status().isNoContent());

        String publishedId = courseRepository.findBySlugAndStatus("german-a1", "published").orElseThrow().getId()
                .toString();

        mockMvc.perform(delete("/api/v1/admin/courses/" + publishedId).with(csrf()).session(adminSession))
                .andExpect(status().isBadRequest());
    }

    @Test
    void adminCoursesRouteRejectsNonAdminRoles() throws Exception {
        userRepository.save(TestUsers.build("student-trying-admin-courses@example.com",
                passwordEncoder.encode("correct-password"), Role.STUDENT, UserStatus.ACTIVE));
        MvcResult loginResult = mockMvc.perform(post("/api/v1/auth/login")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"student-trying-admin-courses@example.com","password":"correct-password"}
                                """))
                .andExpect(status().isNoContent())
                .andReturn();
        MockHttpSession studentSession = (MockHttpSession) loginResult.getRequest().getSession(false);

        mockMvc.perform(get("/api/v1/admin/courses").session(studentSession))
                .andExpect(status().isForbidden());
    }
}
