package com.learningplatform.backend.trial;

import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import com.learningplatform.backend.common.InvalidRequestException;

@WebMvcTest(TrialBookingController.class)
class TrialBookingControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private TrialBookingService trialBookingService;

    @Test
    void bookTrialWithValidRequestReturnsCreated() throws Exception {
        mockMvc.perform(post("/api/v1/public/trial-bookings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"fullName":"Test Student","email":"student@example.com",
                                 "interestedCourseSlug":"arabic-for-beginners","message":"Looking forward"}
                                """))
                .andExpect(status().isCreated());

        verify(trialBookingService).bookTrial(
                new TrialBookingRequest("Test Student", "student@example.com", "arabic-for-beginners",
                        "Looking forward"));
    }

    @Test
    void bookTrialWithBlankFullNameReturnsBadRequest() throws Exception {
        mockMvc.perform(post("/api/v1/public/trial-bookings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"fullName":"","email":"student@example.com",
                                 "interestedCourseSlug":"arabic-for-beginners","message":null}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors").isArray());
    }

    @Test
    void bookTrialWithUnknownCourseSlugReturnsBadRequest() throws Exception {
        doThrow(new InvalidRequestException("No published course found with slug 'does-not-exist'"))
                .when(trialBookingService).bookTrial(new TrialBookingRequest(
                        "Test Student", "student@example.com", "does-not-exist", null));

        mockMvc.perform(post("/api/v1/public/trial-bookings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"fullName":"Test Student","email":"student@example.com",
                                 "interestedCourseSlug":"does-not-exist","message":null}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Invalid request"));
    }
}
