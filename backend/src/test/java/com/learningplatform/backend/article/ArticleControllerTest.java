package com.learningplatform.backend.article;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDate;
import java.util.List;
import java.util.NoSuchElementException;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(ArticleController.class)
class ArticleControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ArticleService articleService;

    @Test
    void listArticlesReturnsPublishedArticles() throws Exception {
        when(articleService.listPublishedArticles(any())).thenReturn(List.of(
                new ArticleSummaryDto("new-term-starts-january", "New Term Starts in January", "excerpt",
                        LocalDate.of(2026, 11, 1))));

        mockMvc.perform(get("/api/v1/public/articles"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].slug").value("new-term-starts-january"));
    }

    @Test
    void getArticleBySlugReturnsDetail() throws Exception {
        when(articleService.getBySlug(eq("new-term-starts-january"), any())).thenReturn(
                new ArticleDetailDto("new-term-starts-january", "New Term Starts in January", "excerpt", "body",
                        LocalDate.of(2026, 11, 1)));

        mockMvc.perform(get("/api/v1/public/articles/new-term-starts-january"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.slug").value("new-term-starts-january"))
                .andExpect(jsonPath("$.body").value("body"));
    }

    @Test
    void getArticleByUnknownSlugReturnsNotFound() throws Exception {
        when(articleService.getBySlug(anyString(), any())).thenThrow(new NoSuchElementException("not found"));

        mockMvc.perform(get("/api/v1/public/articles/does-not-exist"))
                .andExpect(status().isNotFound());
    }

    @Test
    void localeQueryParameterIsPassedToTheService() throws Exception {
        when(articleService.listPublishedArticles(eq("de"))).thenReturn(List.of(
                new ArticleSummaryDto("new-term-starts-january", "Neues Semester", "Kurz", LocalDate.of(2026, 11, 1))));

        mockMvc.perform(get("/api/v1/public/articles").param("locale", "de"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].title").value("Neues Semester"));
    }
}
