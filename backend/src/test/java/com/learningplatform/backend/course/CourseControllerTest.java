package com.learningplatform.backend.course;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.NoSuchElementException;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(CourseController.class)
class CourseControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private CourseService courseService;

    @Test
    void listCoursesReturnsSeededCatalog() throws Exception {
        when(courseService.listPublishedCourses(any())).thenReturn(List.of(
                new CourseSummaryDto("arabic-for-beginners", "Arabic for Beginners", "desc", "Beginner", "ar", 8)));

        mockMvc.perform(get("/api/v1/public/courses"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].slug").value("arabic-for-beginners"));
    }

    @Test
    void getCourseBySlugReturnsDetail() throws Exception {
        when(courseService.getBySlug(eq("arabic-for-beginners"), any())).thenReturn(
                new CourseDetailDto("arabic-for-beginners", "Arabic for Beginners", "desc", "Beginner", "ar", 8,
                        List.of("Alphabet")));

        mockMvc.perform(get("/api/v1/public/courses/arabic-for-beginners"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.slug").value("arabic-for-beginners"));
    }

    @Test
    void getCourseByUnknownSlugReturnsNotFound() throws Exception {
        when(courseService.getBySlug(anyString(), any())).thenThrow(new NoSuchElementException("not found"));

        mockMvc.perform(get("/api/v1/public/courses/does-not-exist"))
                .andExpect(status().isNotFound());
    }

    @Test
    void localeQueryParameterIsPassedToTheService() throws Exception {
        when(courseService.listPublishedCourses(eq("ar"))).thenReturn(List.of(
                new CourseSummaryDto("arabic-for-beginners", "العربية للمبتدئين", "desc", "Beginner", "ar", 8)));

        mockMvc.perform(get("/api/v1/public/courses").param("locale", "ar"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].title").value("العربية للمبتدئين"));
    }
}
