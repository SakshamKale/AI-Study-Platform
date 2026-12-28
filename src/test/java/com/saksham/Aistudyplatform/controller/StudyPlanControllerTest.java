package com.saksham.Aistudyplatform.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDate;
import java.util.List;
import java.time.LocalTime;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import com.saksham.Aistudyplatform.dto.GeneratedPlannerAvailability;
import com.saksham.Aistudyplatform.dto.GeneratedPlannerExam;
import com.saksham.Aistudyplatform.dto.StudyPlanDetailsRequest;
import com.saksham.Aistudyplatform.dto.StudyPlanDraftRequest;
import com.saksham.Aistudyplatform.dto.StudyPlanDraftResponse;
import com.saksham.Aistudyplatform.dto.StudyPlanExtractResponse;
import com.saksham.Aistudyplatform.dto.StudyPlanResponse;
import com.saksham.Aistudyplatform.dto.StudyPlanSessionData;
import com.saksham.Aistudyplatform.dto.StudyPlanSaveRequest;
import com.saksham.Aistudyplatform.exception.GlobalExceptionHandler;
import com.saksham.Aistudyplatform.exception.UnreadableTimetableImageException;
import com.saksham.Aistudyplatform.dto.StudyPlanTextRequest;
import com.saksham.Aistudyplatform.service.StudyPlanDraftService;
import com.saksham.Aistudyplatform.service.StudyPlanService;
import com.saksham.Aistudyplatform.service.StudyPlanTextService;

@ExtendWith(MockitoExtension.class)
class StudyPlanControllerTest {

    @Mock private StudyPlanDraftService studyPlanDraftService;
    @Mock private StudyPlanService studyPlanService;
    @Mock private StudyPlanTextService studyPlanTextService;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(
                        new StudyPlanController(studyPlanDraftService, studyPlanService, studyPlanTextService))
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void returnsPlanDraftForValidRequest() throws Exception {
        LocalDate examDate = LocalDate.now().plusDays(10);
        when(studyPlanDraftService.generateDraft(any())).thenReturn(new StudyPlanDraftResponse(examDate,
                List.of(new StudyPlanSessionData(examDate.minusDays(1),
                        java.time.LocalTime.of(17, 0), java.time.LocalTime.of(18, 0),
                        "Java — Collections", "Review maps and sets"))));

        mockMvc.perform(post("/api/study-plans/draft")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"examDate":"%s","weeklyAvailability":[
                                  {"dayOfWeek":"MONDAY","startTime":"17:00:00","endTime":"19:00:00"}
                                ]}
                                """.formatted(examDate)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.examDate").value(examDate.toString()))
                .andExpect(jsonPath("$.sessions[0].topicName").value("Java — Collections"));

        verify(studyPlanDraftService).generateDraft(any(StudyPlanDraftRequest.class));
    }

    @Test
    void typedPlannerTextReturnsTheExistingDraftShape() throws Exception {
        LocalDate examDate = LocalDate.now().plusDays(10);
        when(studyPlanTextService.generateDraftFromText(any())).thenReturn(new StudyPlanDraftResponse(examDate,
                List.of(new StudyPlanSessionData(examDate.minusDays(1),
                        LocalTime.of(17, 0), LocalTime.of(18, 0),
                        "Java Programming — Collections", "Review maps"))));

        mockMvc.perform(post("/api/study-plans/from-text")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"freeTimeText":"Monday 5 to 7","timetableText":"Java exam covering Collections"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.examDate").value(examDate.toString()))
                .andExpect(jsonPath("$.sessions[0].topicName").value("Java Programming — Collections"));

        verify(studyPlanTextService).generateDraftFromText(any(StudyPlanTextRequest.class));
        verify(studyPlanService, never()).save(any());
    }

    @Test
    void extractedDetailsAreReturnedForCorrection() throws Exception {
        GeneratedPlannerExam exam = new GeneratedPlannerExam();
        exam.setSubject("Java Programming");
        exam.setExamDate(LocalDate.now().plusDays(10));
        exam.setUnits(List.of("Collections"));
        GeneratedPlannerAvailability window = new GeneratedPlannerAvailability();
        window.setDayOfWeek(java.time.DayOfWeek.MONDAY);
        window.setStartTime(LocalTime.of(17, 0));
        window.setEndTime(LocalTime.of(19, 0));
        when(studyPlanTextService.extractFromText(any())).thenReturn(new StudyPlanExtractResponse(
                List.of(exam), List.of(window), List.of("Each exam date must be a future date")));

        mockMvc.perform(post("/api/study-plans/extract-text")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"freeTimeText":"Monday 5 to 7","timetableText":"Java exam"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.exams[0].units[0]").value("Collections"))
                .andExpect(jsonPath("$.issues[0]").value("Each exam date must be a future date"));
    }

    @Test
    void imageExtractionAcceptsOneUploadedFile() throws Exception {
        when(studyPlanTextService.extractFromImage(eq("Monday 5 to 7"), any()))
                .thenReturn(new StudyPlanExtractResponse(List.of(), List.of(), List.of()));

        mockMvc.perform(multipart("/api/study-plans/extract-image")
                        .file(new MockMultipartFile("file", "timetable.png", "image/png", new byte[] {1, 2, 3}))
                        .param("freeTimeText", "Monday 5 to 7"))
                .andExpect(status().isOk());
    }

    @Test
    void unreadableTimetableImageReturnsUnprocessableContent() throws Exception {
        when(studyPlanTextService.extractFromImage(eq("Monday 5 to 7"), any()))
                .thenThrow(new UnreadableTimetableImageException("The timetable image could not be read"));

        mockMvc.perform(multipart("/api/study-plans/extract-image")
                        .file(new MockMultipartFile("file", "timetable.png", "image/png", new byte[] {1, 2, 3}))
                        .param("freeTimeText", "Monday 5 to 7"))
                .andExpect(status().isUnprocessableContent());
    }

    @Test
    void correctedDetailsReturnTheExistingDraftShape() throws Exception {
        LocalDate examDate = LocalDate.now().plusDays(10);
        when(studyPlanTextService.generateDraftFromDetails(any())).thenReturn(new StudyPlanDraftResponse(examDate,
                List.of(new StudyPlanSessionData(examDate.minusDays(1),
                        LocalTime.of(17, 0), LocalTime.of(18, 0),
                        "Java Programming — Collections", "Review maps"))));

        mockMvc.perform(post("/api/study-plans/from-details")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"exams":[{"subject":"Java Programming","examDate":"%s","units":["Collections"]}],
                                 "weeklyAvailability":[{"dayOfWeek":"MONDAY","startTime":"17:00:00","endTime":"19:00:00"}]}
                                """.formatted(examDate)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sessions[0].topicName").value("Java Programming — Collections"));

        verify(studyPlanTextService).generateDraftFromDetails(any(StudyPlanDetailsRequest.class));
        verify(studyPlanService, never()).save(any());
    }

    @Test
    void blankTypedPlannerTextIsRejected() throws Exception {
        mockMvc.perform(post("/api/study-plans/from-text")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"freeTimeText":"","timetableText":"Java exam"}
                                """))
                .andExpect(status().isBadRequest());

        verify(studyPlanTextService, never()).generateDraftFromText(any());
    }

    @Test
    void rejectsInvalidAvailabilityBeforeCallingService() throws Exception {
        mockMvc.perform(post("/api/study-plans/draft")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"examDate":"%s","weeklyAvailability":[
                                  {"dayOfWeek":"MONDAY","startTime":"19:00:00","endTime":"17:00:00"}
                                ]}
                                """.formatted(LocalDate.now().plusDays(10))))
                .andExpect(status().isBadRequest());

        verify(studyPlanDraftService, never()).generateDraft(any());
    }

    @Test
    void explicitlySavesReviewedPlanAndReturnsCreatedResponse() throws Exception {
        LocalDate examDate = LocalDate.now().plusDays(10);
        when(studyPlanService.save(any())).thenReturn(new StudyPlanResponse(42L, examDate,
                java.time.Instant.parse("2026-12-26T10:00:00Z"),
                List.of(new StudyPlanSessionData(examDate.minusDays(1),
                        LocalTime.of(17, 0), LocalTime.of(18, 0), "Java — Collections", "Review maps"))));

        mockMvc.perform(post("/api/study-plans")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"examDate":"%s","sessions":[
                                  {"studyDate":"%s","startTime":"17:00:00","endTime":"18:00:00",
                                   "topicName":"Java — Collections","goal":"Review maps"}
                                ]}
                                """.formatted(examDate, examDate.minusDays(1))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(42))
                .andExpect(jsonPath("$.sessions[0].goal").value("Review maps"));

        verify(studyPlanService).save(any(StudyPlanSaveRequest.class));
    }

    @Test
    void rejectsInvalidSavedSessionBeforeCallingService() throws Exception {
        LocalDate examDate = LocalDate.now().plusDays(10);
        mockMvc.perform(post("/api/study-plans")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"examDate":"%s","sessions":[
                                  {"studyDate":"%s","startTime":"18:00:00","endTime":"17:00:00",
                                   "topicName":"Java — Collections","goal":"Review maps"}
                                ]}
                                """.formatted(examDate, examDate.minusDays(1))))
                .andExpect(status().isBadRequest());

        verify(studyPlanService, never()).save(any());
    }

    @Test
    void listsAndReadsSavedPlans() throws Exception {
        LocalDate examDate = LocalDate.now().plusDays(10);
        StudyPlanResponse plan = new StudyPlanResponse(42L, examDate,
                java.time.Instant.parse("2026-12-26T10:00:00Z"), List.of());
        when(studyPlanService.listMine()).thenReturn(List.of(plan));
        when(studyPlanService.getMine(42L)).thenReturn(plan);

        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get("/api/study-plans"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(42));
        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get("/api/study-plans/42"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.examDate").value(examDate.toString()));
    }

    @Test
    void deletesSavedPlanWithNoContentResponse() throws Exception {
        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete("/api/study-plans/42"))
                .andExpect(status().isNoContent());

        verify(studyPlanService).deleteMine(42L);
    }
}
