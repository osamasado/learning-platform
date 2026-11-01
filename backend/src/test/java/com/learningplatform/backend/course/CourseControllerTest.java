package com.learningplatform.backend.course;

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
        when(courseService.listPublishedCourses()).thenReturn(List.of(
                new CourseSummaryDto("arabic-for-beginners", "Arabic for Beginners", "desc", "Beginner", "ar", 8)));

        mockMvc.perform(get("/api/v1/public/courses"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].slug").value("arabic-for-beginners"));
    }

    @Test
    void getCourseBySlugReturnsDetail() throws Exception {
        when(courseService.getBySlug(eq("arabic-for-beginners"))).thenReturn(
                new CourseDetailDto("arabic-for-beginners", "Arabic for Beginners", "desc", "Beginner", "ar", 8,
                        List.of("Alphabet")));

        mockMvc.perform(get("/api/v1/public/courses/arabic-for-beginners"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.slug").value("arabic-for-beginners"));
    }

    @Test
    void getCourseByUnknownSlugReturnsNotFound() throws Exception {
        when(courseService.getBySlug(anyString())).thenThrow(new NoSuchElementException("not found"));

        mockMvc.perform(get("/api/v1/public/courses/does-not-exist"))
                .andExpect(status().isNotFound());
    }
}
