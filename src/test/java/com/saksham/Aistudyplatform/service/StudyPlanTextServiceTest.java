package com.saksham.Aistudyplatform.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;

import com.saksham.Aistudyplatform.ai.PlannerInputExtractor;
import com.saksham.Aistudyplatform.ai.TimetableImageExtractor;
import com.saksham.Aistudyplatform.dto.GeneratedPlannerAvailability;
import com.saksham.Aistudyplatform.dto.GeneratedPlannerExam;
import com.saksham.Aistudyplatform.dto.GeneratedPlannerInputPayload;
import com.saksham.Aistudyplatform.dto.StudyContextSnapshot;
import com.saksham.Aistudyplatform.dto.StudyPlanDraftRequest;
import com.saksham.Aistudyplatform.dto.StudyPlanDraftResponse;
import com.saksham.Aistudyplatform.dto.StudyPlanTextRequest;
import com.saksham.Aistudyplatform.dto.StudyTopicContext;
import com.saksham.Aistudyplatform.dto.SyllabusPageResponse;
import com.saksham.Aistudyplatform.exception.InvalidStudyPlanException;

@ExtendWith(MockitoExtension.class)
class StudyPlanTextServiceTest {

    @Mock private StudyContextService studyContextService;
    @Mock private PlannerInputExtractor plannerInputExtractor;
    @Mock private TimetableImageExtractor timetableImageExtractor;
    @Mock private TimetableImageValidator timetableImageValidator;
    @Mock private StudyPlanDraftService studyPlanDraftService;
    @Mock private PdfTextExtractor pdfTextExtractor;

    private StudyPlanTextService service;
    private StudyTopicContext collections;

    @BeforeEach
    void setUp() {
        service = new StudyPlanTextService(
                studyContextService,
                plannerInputExtractor,
                timetableImageExtractor,
                timetableImageValidator,
                studyPlanDraftService,
                pdfTextExtractor);
        collections = new StudyTopicContext(7L, "Java Programming", "Collections", false);
    }

    @Test
    void typedTextProducesAnUnsavedDraftForMatchedOwnedUnits() {
        LocalDate examDate = LocalDate.now().plusDays(10);
        when(studyContextService.loadCurrentUserContext()).thenReturn(context());
        when(plannerInputExtractor.extract(eq("Monday 5 to 7"), eq("Java exam"), any()))
                .thenReturn(payload(examDate, "Collections"));
        when(studyPlanDraftService.generateDraft(any(), any()))
                .thenReturn(new StudyPlanDraftResponse(examDate, List.of()));

        StudyPlanDraftResponse response = service.generateDraftFromText(
                new StudyPlanTextRequest("Monday 5 to 7", "Java exam"));

        assertEquals(examDate, response.examDate());
        ArgumentCaptor<StudyPlanDraftRequest> request = ArgumentCaptor.forClass(StudyPlanDraftRequest.class);
        ArgumentCaptor<StudyContextSnapshot> matched = ArgumentCaptor.forClass(StudyContextSnapshot.class);
        verify(studyPlanDraftService).generateDraft(request.capture(), matched.capture());
        assertEquals(examDate, request.getValue().examDate());
        assertEquals(DayOfWeek.MONDAY, request.getValue().weeklyAvailability().get(0).dayOfWeek());
        assertEquals(List.of(collections), matched.getValue().topics());
    }

    @Test
    void unknownUnitDoesNotCreateADraft() {
        when(studyContextService.loadCurrentUserContext()).thenReturn(context());
        when(plannerInputExtractor.extract(any(), any(), any()))
                .thenReturn(payload(LocalDate.now().plusDays(10), "Graphs"));

        assertThrows(InvalidStudyPlanException.class, () -> service.generateDraftFromText(
                new StudyPlanTextRequest("Monday 5 to 7", "Java exam on graphs")));
        verify(studyPlanDraftService, never()).generateDraft(any(), any());
    }

    @Test
    void extractReturnsIssuesSoTheLearnerCanCorrectDetails() {
        when(studyContextService.loadCurrentUserContext()).thenReturn(context());
        when(plannerInputExtractor.extract(any(), any(), any()))
                .thenReturn(payload(LocalDate.now().minusDays(1), "Graphs"));

        var extracted = service.extractFromText(new StudyPlanTextRequest("Monday 5 to 7", "Java exam"));

        assertEquals(2, extracted.issues().size());
        verify(studyPlanDraftService, never()).generateDraft(any(), any());
    }

    @Test
    void correctedDetailsContinueThroughTheExistingPlanner() {
        LocalDate examDate = LocalDate.now().plusDays(10);
        when(studyContextService.loadCurrentUserContext()).thenReturn(context());
        when(studyPlanDraftService.generateDraft(any(), any()))
                .thenReturn(new StudyPlanDraftResponse(examDate, List.of()));
        GeneratedPlannerInputPayload corrected = payload(examDate, "Collections");

        StudyPlanDraftResponse response = service.generateDraftFromDetails(
                new com.saksham.Aistudyplatform.dto.StudyPlanDetailsRequest(
                        corrected.getExams(), corrected.getWeeklyAvailability()));

        assertEquals(examDate, response.examDate());
        verify(studyPlanDraftService).generateDraft(any(), any());
    }

    @Test
    void imageExtractReturnsDetailsWithoutCreatingADraft() {
        LocalDate examDate = LocalDate.now().plusDays(10);
        MockMultipartFile image = new MockMultipartFile("file", "timetable.png", "image/png", new byte[] {1, 2, 3});
        when(studyContextService.loadCurrentUserContext()).thenReturn(context());
        when(timetableImageValidator.validate(image))
                .thenReturn(new TimetableImageValidator.ValidatedTimetableImage(new byte[] {1, 2, 3}, "image/png"));
        when(timetableImageExtractor.extract(eq("Monday 5 to 7"), any(), eq("image/png"), any()))
                .thenReturn(payload(examDate, "Collections"));

        var extracted = service.extractFromImage("Monday 5 to 7", image);

        assertEquals("Collections", extracted.exams().get(0).getUnits().get(0));
        assertEquals(0, extracted.issues().size());
        verify(studyPlanDraftService, never()).generateDraft(any(), any());
    }

    @Test
    void pdfTimetableExtractsTextWithoutCreatingADraft() {
        LocalDate examDate = LocalDate.now().plusDays(10);
        MockMultipartFile pdf = new MockMultipartFile(
                "file", "timetable.pdf", "application/pdf", "%PDF-1.4 timetable".getBytes());
        when(studyContextService.loadCurrentUserContext()).thenReturn(context());
        when(pdfTextExtractor.extract(pdf, 20)).thenReturn(List.of(
                new SyllabusPageResponse(1, "Java exam Collections")));
        when(plannerInputExtractor.extract(eq("Monday 5 to 7"), eq("Java exam Collections"), any()))
                .thenReturn(payload(examDate, "Collections"));

        var extracted = service.extractFromImage("Monday 5 to 7", pdf);

        assertEquals("Collections", extracted.exams().get(0).getUnits().get(0));
        verify(timetableImageValidator, never()).validate(any());
        verify(studyPlanDraftService, never()).generateDraft(any(), any());
    }

    @Test
    void pastExamDateDoesNotCreateADraft() {
        when(studyContextService.loadCurrentUserContext()).thenReturn(context());
        when(plannerInputExtractor.extract(any(), any(), any()))
                .thenReturn(payload(LocalDate.now().minusDays(1), "Collections"));

        assertThrows(InvalidStudyPlanException.class, () -> service.generateDraftFromText(
                new StudyPlanTextRequest("Monday 5 to 7", "Java exam yesterday")));
        verify(studyPlanDraftService, never()).generateDraft(any(), any());
    }

    private StudyContextSnapshot context() {
        return new StudyContextSnapshot(List.of(collections), List.of(), List.of());
    }

    private GeneratedPlannerInputPayload payload(LocalDate examDate, String unit) {
        GeneratedPlannerExam exam = new GeneratedPlannerExam();
        exam.setSubject("Java Programming");
        exam.setExamDate(examDate);
        exam.setUnits(List.of(unit));
        GeneratedPlannerAvailability window = new GeneratedPlannerAvailability();
        window.setDayOfWeek(DayOfWeek.MONDAY);
        window.setStartTime(LocalTime.of(17, 0));
        window.setEndTime(LocalTime.of(19, 0));
        GeneratedPlannerInputPayload payload = new GeneratedPlannerInputPayload();
        payload.setExams(List.of(exam));
        payload.setWeeklyAvailability(List.of(window));
        return payload;
    }
}
