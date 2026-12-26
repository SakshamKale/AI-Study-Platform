package com.saksham.Aistudyplatform.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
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
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.saksham.Aistudyplatform.ai.StudyPlanGenerator;
import com.saksham.Aistudyplatform.dto.GeneratedStudyPlanPayload;
import com.saksham.Aistudyplatform.dto.GeneratedStudyPlanSession;
import com.saksham.Aistudyplatform.dto.StudyAvailabilityWindow;
import com.saksham.Aistudyplatform.dto.StudyContextSnapshot;
import com.saksham.Aistudyplatform.dto.StudyPlanDraftRequest;
import com.saksham.Aistudyplatform.dto.StudyTopicContext;
import com.saksham.Aistudyplatform.exception.AiGenerationException;
import com.saksham.Aistudyplatform.exception.StudyPlanPrerequisiteException;

@ExtendWith(MockitoExtension.class)
class StudyPlanDraftServiceTest {

    @Mock private StudyContextService studyContextService;
    @Mock private StudyPlanGenerator studyPlanGenerator;

    private StudyPlanDraftService service;
    private StudyPlanDraftRequest request;
    private StudyContextSnapshot context;

    @BeforeEach
    void setUp() {
        service = new StudyPlanDraftService(studyContextService, studyPlanGenerator);
        request = new StudyPlanDraftRequest(LocalDate.now().plusDays(10),
                List.of(new StudyAvailabilityWindow(DayOfWeek.MONDAY,
                        LocalTime.of(17, 0), LocalTime.of(20, 0))));
        context = new StudyContextSnapshot(
                List.of(new StudyTopicContext(1L, "Java", "Collections", false)), List.of(), List.of());
        lenient().when(studyContextService.loadCurrentUserContext()).thenReturn(context);
    }

    @Test
    void returnsValidatedDraftWithoutSavingIt() {
        when(studyPlanGenerator.generate(request, context)).thenReturn(payload(
                session(nextDate(DayOfWeek.MONDAY), "17:30", "18:30", "Java", "Collections")));

        var draft = service.generateDraft(request);

        assertEquals(request.examDate(), draft.examDate());
        assertEquals("Java — Collections", draft.sessions().getFirst().topicName());
        assertEquals(LocalTime.of(17, 30), draft.sessions().getFirst().startTime());
        verify(studyPlanGenerator).generate(request, context);
    }

    @Test
    void rejectsSessionOutsideTheUserAvailability() {
        when(studyPlanGenerator.generate(request, context)).thenReturn(payload(
                session(nextDate(DayOfWeek.MONDAY), "16:00", "17:00", "Java", "Collections")));

        assertThrows(AiGenerationException.class, () -> service.generateDraft(request));
    }

    @Test
    void rejectsSessionForTopicThatTheUserDoesNotOwn() {
        when(studyPlanGenerator.generate(request, context)).thenReturn(payload(
                session(nextDate(DayOfWeek.MONDAY), "17:30", "18:30", "Java", "Reflection")));

        assertThrows(AiGenerationException.class, () -> service.generateDraft(request));
    }

    @Test
    void rejectsOverlappingSessions() {
        LocalDate studyDate = nextDate(DayOfWeek.MONDAY);
        when(studyPlanGenerator.generate(request, context)).thenReturn(payload(
                session(studyDate, "17:00", "18:00", "Java", "Collections"),
                session(studyDate, "17:30", "19:00", "Java", "Collections")));

        assertThrows(AiGenerationException.class, () -> service.generateDraft(request));
    }

    @Test
    void refusesToCallGeminiWhenTheUserHasNoTopics() {
        when(studyContextService.loadCurrentUserContext())
                .thenReturn(new StudyContextSnapshot(List.of(), List.of(), List.of()));

        assertThrows(StudyPlanPrerequisiteException.class, () -> service.generateDraft(request));

        verify(studyPlanGenerator, never()).generate(request, context);
    }

    @Test
    void refusesToCallGeminiWhenNoAvailabilityFitsBeforeExamDate() {
        LocalDate tomorrow = LocalDate.now().plusDays(1);
        DayOfWeek dayAfterTomorrow = tomorrow.plusDays(1).getDayOfWeek();
        StudyPlanDraftRequest impossible = new StudyPlanDraftRequest(
                tomorrow.plusDays(1),
                List.of(new StudyAvailabilityWindow(dayAfterTomorrow,
                        LocalTime.of(17, 0), LocalTime.of(19, 0))));

        assertThrows(StudyPlanPrerequisiteException.class, () -> service.generateDraft(impossible));

        verify(studyPlanGenerator, never()).generate(any(), any());
    }

    @Test
    void normalizesCaseInsensitiveOwnedTopicsAndRepairsInitialScheduleConflict() {
        LocalDate studyDate = nextDate(DayOfWeek.MONDAY);
        GeneratedStudyPlanPayload invalidFirst = payload(
                session(studyDate, "16:00", "17:00", "Java", "Collections"));
        GeneratedStudyPlanPayload repairedSecond = payload(
                session(studyDate, "17:00", "18:00", "java", "collections"));

        when(studyPlanGenerator.generate(request, context)).thenReturn(invalidFirst);
        when(studyPlanGenerator.generateWithFeedback(
                eq(request), eq(context), eq(invalidFirst), any(String.class)))
                .thenReturn(repairedSecond);

        var draft = service.generateDraft(request);

        assertEquals(1, draft.sessions().size());
        assertEquals("Java — Collections", draft.sessions().getFirst().topicName());
        verify(studyPlanGenerator).generateWithFeedback(
                eq(request), eq(context), eq(invalidFirst), any(String.class));
    }

    private GeneratedStudyPlanPayload payload(GeneratedStudyPlanSession... sessions) {
        GeneratedStudyPlanPayload payload = new GeneratedStudyPlanPayload();
        payload.setSessions(List.of(sessions));
        return payload;
    }

    private GeneratedStudyPlanSession session(
            LocalDate date, String start, String end, String subject, String topic) {
        GeneratedStudyPlanSession session = new GeneratedStudyPlanSession();
        session.setStudyDate(date);
        session.setStartTime(LocalTime.parse(start));
        session.setEndTime(LocalTime.parse(end));
        session.setSubject(subject);
        session.setTopic(topic);
        session.setGoal("Study this topic");
        return session;
    }

    private LocalDate nextDate(DayOfWeek dayOfWeek) {
        LocalDate date = LocalDate.now().plusDays(1);
        while (date.getDayOfWeek() != dayOfWeek) {
            date = date.plusDays(1);
        }
        return date;
    }
}
