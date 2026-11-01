package com.learningplatform.backend.course;

import static org.hamcrest.Matchers.greaterThan;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(CourseController.class)
@Import(CourseService.class)
class CourseControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void listCoursesReturnsSeededCatalog() throws Exception {
        mockMvc.perform(get("/api/v1/public/courses"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(greaterThan(0)));
    }

    @Test
    void getCourseBySlugReturnsDetail() throws Exception {
        mockMvc.perform(get("/api/v1/public/courses/arabic-for-beginners"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.slug").value("arabic-for-beginners"));
    }

    @Test
    void getCourseByUnknownSlugReturnsNotFound() throws Exception {
        mockMvc.perform(get("/api/v1/public/courses/does-not-exist"))
                .andExpect(status().isNotFound());
    }
}
