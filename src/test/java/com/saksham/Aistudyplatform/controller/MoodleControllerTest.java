package com.saksham.Aistudyplatform.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import com.saksham.Aistudyplatform.dto.MoodleConnectionCheckResponse;
import com.saksham.Aistudyplatform.exception.GlobalExceptionHandler;
import com.saksham.Aistudyplatform.exception.InvalidMoodleConnectionException;
import com.saksham.Aistudyplatform.dto.MoodleImportJobResponse;
import com.saksham.Aistudyplatform.service.MoodleConnectionService;
import com.saksham.Aistudyplatform.service.MoodleCourseImportService;
import com.saksham.Aistudyplatform.service.MoodleImportJobService;

@ExtendWith(MockitoExtension.class)
class MoodleControllerTest {

    @Mock
    private MoodleConnectionService moodleConnectionService;

    @Mock
    private MoodleCourseImportService moodleCourseImportService;

    @Mock
    private MoodleImportJobService moodleImportJobService;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders
                .standaloneSetup(new MoodleController(
                        moodleConnectionService, moodleCourseImportService, moodleImportJobService))
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void connectionCheckReturnsSiteStatusWithoutTheToken() throws Exception {
        when(moodleConnectionService.check(any())).thenReturn(new MoodleConnectionCheckResponse(
                "https://moodle.example.edu",
                "Campus Moodle",
                true,
                true,
                List.of(),
                "Moodle connection is ready for a later course import."));

        mockMvc.perform(post("/api/moodle/connection-check")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"siteUrl":"https://moodle.example.edu","token":"secret-token"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.siteName").value("Campus Moodle"))
                .andExpect(jsonPath("$.ready").value(true))
                .andExpect(jsonPath("$.token").doesNotExist());
    }

    @Test
    void invalidMoodleConnectionReturnsBadRequest() throws Exception {
        when(moodleConnectionService.check(any()))
                .thenThrow(new InvalidMoodleConnectionException("Moodle site URL must use HTTPS"));

        mockMvc.perform(post("/api/moodle/connection-check")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"siteUrl":"http://moodle.example.edu","token":"secret-token"}
                                """))
                .andExpect(status().isBadRequest());
    }

    @Test
    void startImportReturnsJobWithoutTheToken() throws Exception {
        when(moodleImportJobService.start(any())).thenReturn(new MoodleImportJobResponse(
                4L, "QUEUED", 0, 0, 0, "Waiting to start", 0, List.of(), null));

        mockMvc.perform(post("/api/moodle/imports")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"siteUrl":"https://moodle.example.edu","token":"secret-token"}
                                """))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.id").value(4))
                .andExpect(jsonPath("$.status").value("QUEUED"))
                .andExpect(jsonPath("$.token").doesNotExist());
    }

    @Test
    void blankTokenIsRejected() throws Exception {
        mockMvc.perform(post("/api/moodle/connection-check")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"siteUrl":"https://moodle.example.edu","token":""}
                                """))
                .andExpect(status().isBadRequest());
    }
}
