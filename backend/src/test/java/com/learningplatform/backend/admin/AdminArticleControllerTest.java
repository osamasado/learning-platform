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
import com.learningplatform.backend.article.ArticleRepository;
import com.learningplatform.backend.security.Role;
import com.learningplatform.backend.security.TestUsers;
import com.learningplatform.backend.security.UserRepository;
import com.learningplatform.backend.security.UserStatus;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
@Transactional
class AdminArticleControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private ArticleRepository articleRepository;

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

    private String articleBody(String slug, String status) {
        return """
                {"slug":"%s","status":"%s","publishedOn":"2026-11-01",
                 "translations":[{"locale":"en","title":"Test Article","excerpt":"Short.","body":"Body text."}]}
                """.formatted(slug, status);
    }

    private String createArticle(MockHttpSession session, String slug, String status) throws Exception {
        mockMvc.perform(post("/api/v1/admin/articles")
                        .with(csrf())
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(articleBody(slug, status)))
                .andExpect(status().isCreated());
        return articleRepository.findAll().stream().filter(a -> a.getSlug().equals(slug)).findFirst().orElseThrow()
                .getId().toString();
    }

    @Test
    void createArticlePersistsDraftWithTranslation() throws Exception {
        MockHttpSession admin = loginAs("admin-create-article@example.com", Role.ADMIN);

        mockMvc.perform(post("/api/v1/admin/articles")
                        .with(csrf())
                        .session(admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(articleBody("new-draft-article", "draft")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.slug").value("new-draft-article"))
                .andExpect(jsonPath("$.status").value("draft"))
                .andExpect(jsonPath("$.publishedOn").value("2026-11-01"))
                .andExpect(jsonPath("$.translations[0].locale").value("en"))
                .andExpect(jsonPath("$.translations[0].body").value("Body text."));
    }

    @Test
    void createArticleWithDuplicateSlugReturnsBadRequest() throws Exception {
        MockHttpSession admin = loginAs("admin-dup-article@example.com", Role.ADMIN);
        createArticle(admin, "dup-article", "draft");

        mockMvc.perform(post("/api/v1/admin/articles")
                        .with(csrf())
                        .session(admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(articleBody("dup-article", "draft")))
                .andExpect(status().isBadRequest());
    }

    @Test
    void createArticleWithInvalidSlugOrDuplicateLocaleReturnsBadRequest() throws Exception {
        MockHttpSession admin = loginAs("admin-invalid-article@example.com", Role.ADMIN);

        mockMvc.perform(post("/api/v1/admin/articles")
                        .with(csrf())
                        .session(admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(articleBody("Not A Valid Slug", "draft")))
                .andExpect(status().isBadRequest());

        mockMvc.perform(post("/api/v1/admin/articles")
                        .with(csrf())
                        .session(admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"slug":"two-en","status":"draft","publishedOn":"2026-11-01",
                                 "translations":[
                                  {"locale":"en","title":"A","excerpt":"B","body":"C"},
                                  {"locale":"en","title":"D","excerpt":"E","body":"F"}]}
                                """))
                .andExpect(status().isBadRequest());
    }

    @Test
    void getAndListIncludeDraftArticles() throws Exception {
        MockHttpSession admin = loginAs("admin-list-article@example.com", Role.ADMIN);
        String id = createArticle(admin, "listable-draft-article", "draft");

        mockMvc.perform(get("/api/v1/admin/articles/" + id).session(admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.slug").value("listable-draft-article"));

        mockMvc.perform(get("/api/v1/admin/articles").session(admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.slug == 'listable-draft-article')]").exists());
    }

    @Test
    void updateArticleReplacesTranslationsAndFields() throws Exception {
        MockHttpSession admin = loginAs("admin-update-article@example.com", Role.ADMIN);
        String id = createArticle(admin, "updatable-article", "draft");

        mockMvc.perform(patch("/api/v1/admin/articles/" + id)
                        .with(csrf())
                        .session(admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"slug":"updatable-article","status":"published","publishedOn":"2026-12-24",
                                 "translations":[{"locale":"de","title":"Neu","excerpt":"Kurz.","body":"Text."}]}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("published"))
                .andExpect(jsonPath("$.publishedOn").value("2026-12-24"))
                .andExpect(jsonPath("$.translations.length()").value(1))
                .andExpect(jsonPath("$.translations[0].locale").value("de"));
    }

    @Test
    void publishingMakesArticleVisibleOnPublicApi() throws Exception {
        MockHttpSession admin = loginAs("admin-publish-article@example.com", Role.ADMIN);
        String id = createArticle(admin, "publish-me", "draft");

        mockMvc.perform(get("/api/v1/public/articles/publish-me")).andExpect(status().isNotFound());

        mockMvc.perform(patch("/api/v1/admin/articles/" + id)
                        .with(csrf())
                        .session(admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(articleBody("publish-me", "published")))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/v1/public/articles/publish-me"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Test Article"));
    }

    @Test
    void deleteDraftSucceedsButPublishedArticleIsRejected() throws Exception {
        MockHttpSession admin = loginAs("admin-delete-article@example.com", Role.ADMIN);
        String draftId = createArticle(admin, "deletable-draft-article", "draft");
        String publishedId = createArticle(admin, "undeletable-published-article", "published");

        mockMvc.perform(delete("/api/v1/admin/articles/" + draftId).with(csrf()).session(admin))
                .andExpect(status().isNoContent());
        mockMvc.perform(delete("/api/v1/admin/articles/" + publishedId).with(csrf()).session(admin))
                .andExpect(status().isBadRequest());
    }

    @Test
    void adminArticlesRouteRejectsNonAdminAndAnonymous() throws Exception {
        MockHttpSession student = loginAs("student-trying-admin-articles@example.com", Role.STUDENT);

        mockMvc.perform(get("/api/v1/admin/articles").session(student)).andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/admin/articles")).andExpect(status().isUnauthorized());
    }
}
