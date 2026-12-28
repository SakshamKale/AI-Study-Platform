package com.saksham.Aistudyplatform.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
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
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;

import com.saksham.Aistudyplatform.dto.MoodleAvailableCourseResponse;
import com.saksham.Aistudyplatform.dto.MoodleConnectionCheckResponse;
import com.saksham.Aistudyplatform.exception.GlobalExceptionHandler;
import com.saksham.Aistudyplatform.exception.InvalidMoodleConnectionException;
import com.saksham.Aistudyplatform.dto.MoodleImportJobResponse;
import com.saksham.Aistudyplatform.dto.MoodleImportedFileResponse;
import com.saksham.Aistudyplatform.dto.MoodleUnitWorkspaceResponse;
import com.saksham.Aistudyplatform.dto.NoteResponse;
import com.saksham.Aistudyplatform.dto.SyllabusChatResponse;
import com.saksham.Aistudyplatform.entity.NoteSource;
import com.saksham.Aistudyplatform.exception.MoodleCourseNotFoundException;
import com.saksham.Aistudyplatform.exception.TopicNotFoundException;
import com.saksham.Aistudyplatform.service.MoodleConnectionService;
import com.saksham.Aistudyplatform.service.MoodleCourseDeleteService;
import com.saksham.Aistudyplatform.service.MoodleCourseImportService;
import com.saksham.Aistudyplatform.service.MoodleImportJobService;
import com.saksham.Aistudyplatform.service.MoodleUnitFileService;
import com.saksham.Aistudyplatform.service.MoodleUnitStudyService;

@ExtendWith(MockitoExtension.class)
class MoodleControllerTest {

    @Mock
    private MoodleConnectionService moodleConnectionService;

    @Mock
    private MoodleCourseImportService moodleCourseImportService;

    @Mock
    private MoodleImportJobService moodleImportJobService;

    @Mock
    private MoodleUnitStudyService moodleUnitStudyService;

    @Mock
    private MoodleUnitFileService moodleUnitFileService;

    @Mock
    private MoodleCourseDeleteService moodleCourseDeleteService;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders
                .standaloneSetup(new MoodleController(
                        moodleConnectionService,
                        moodleCourseImportService,
                        moodleImportJobService,
                        moodleUnitStudyService,
                        moodleUnitFileService,
                        moodleCourseDeleteService))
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
    void availableCoursesDoNotReturnTheToken() throws Exception {
        when(moodleCourseImportService.listAvailableCourses(any())).thenReturn(List.of(
                new MoodleAvailableCourseResponse(12L, "Java Programming", "JAVA")));

        mockMvc.perform(post("/api/moodle/courses/available")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"siteUrl":"https://moodle.example.edu","token":"secret-token"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].moodleCourseId").value(12))
                .andExpect(jsonPath("$[0].fullName").value("Java Programming"))
                .andExpect(jsonPath("$[0].token").doesNotExist());
    }

    @Test
    void startImportReturnsJobWithoutTheToken() throws Exception {
        when(moodleImportJobService.start(any())).thenReturn(new MoodleImportJobResponse(
                4L, "QUEUED", 0, 0, 0, "Waiting to start", 0, List.of(), null));

        mockMvc.perform(post("/api/moodle/imports")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"siteUrl":"https://moodle.example.edu","token":"secret-token","courseIds":[12]}
                                """))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.id").value(4))
                .andExpect(jsonPath("$.status").value("QUEUED"))
                .andExpect(jsonPath("$.token").doesNotExist());
    }

    @Test
    void startImportRequiresAChosenCourse() throws Exception {
        mockMvc.perform(post("/api/moodle/imports")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"siteUrl":"https://moodle.example.edu","token":"secret-token","courseIds":[]}
                                """))
                .andExpect(status().isBadRequest());
    }

    @Test
    void unitNoteAndChatDoNotReturnAToken() throws Exception {
        when(moodleUnitStudyService.generateUnitNote(21L)).thenReturn(new NoteResponse(
                8L, 21L, "Introduction", "Summary", List.of("A"), List.of("B"), List.of("C"), null,
                NoteSource.AI, null, null));
        when(moodleUnitStudyService.askUnitQuestion(eq(21L), any()))
                .thenReturn(new SyllabusChatResponse("Lists store items.", List.of()));

        mockMvc.perform(post("/api/moodle/units/21/notes"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.title").value("Introduction"))
                .andExpect(jsonPath("$.token").doesNotExist());
        mockMvc.perform(post("/api/moodle/units/21/chat")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"question":"What is a list?"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.answer").value("Lists store items."))
                .andExpect(jsonPath("$.token").doesNotExist());
    }

    @Test
    void missingMoodleUnitReturnsNotFound() throws Exception {
        when(moodleUnitStudyService.generateUnitNote(99L)).thenThrow(new TopicNotFoundException(99L));

        mockMvc.perform(post("/api/moodle/units/99/notes"))
                .andExpect(status().isNotFound());
    }

    @Test
    void unitWorkspaceReturnsHeadingsWithoutAToken() throws Exception {
        when(moodleUnitStudyService.unitWorkspace(21L)).thenReturn(new MoodleUnitWorkspaceResponse(
                21L, "Java Programming", "Introduction", List.of("arrays", "loops"), List.of()));

        mockMvc.perform(get("/api/moodle/units/21"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.unitName").value("Introduction"))
                .andExpect(jsonPath("$.listedTopics[0]").value("arrays"))
                .andExpect(jsonPath("$.token").doesNotExist());
    }

    @Test
    void unitFileUploadDoesNotReturnAToken() throws Exception {
        MockMultipartFile file = new MockMultipartFile(
                "file", "week1.pdf", "application/pdf", new byte[] {1, 2, 3});
        when(moodleUnitFileService.upload(eq(21L), any()))
                .thenReturn(new MoodleImportedFileResponse(9L, "week1.pdf", "REFERENCE", 2, 40));

        mockMvc.perform(multipart("/api/moodle/units/21/files").file(file))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.fileName").value("week1.pdf"))
                .andExpect(jsonPath("$.token").doesNotExist());
    }

    @Test
    void deleteCourseReturnsNoContent() throws Exception {
        mockMvc.perform(delete("/api/moodle/courses/4"))
                .andExpect(status().isNoContent());
    }

    @Test
    void missingCourseDeleteReturnsNotFound() throws Exception {
        org.mockito.Mockito.doThrow(new MoodleCourseNotFoundException(99L))
                .when(moodleCourseDeleteService).deleteOwnedCourse(99L);

        mockMvc.perform(delete("/api/moodle/courses/99"))
                .andExpect(status().isNotFound());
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
