package com.saksham.Aistudyplatform.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.util.ReflectionTestUtils;

import com.saksham.Aistudyplatform.dto.StudyPlanSaveRequest;
import com.saksham.Aistudyplatform.dto.StudyPlanSessionData;
import com.saksham.Aistudyplatform.entity.AppUser;
import com.saksham.Aistudyplatform.entity.StudyPlan;
import com.saksham.Aistudyplatform.exception.InvalidStudyPlanException;
import com.saksham.Aistudyplatform.exception.StudyPlanNotFoundException;
import com.saksham.Aistudyplatform.repository.AppUserRepository;
import com.saksham.Aistudyplatform.repository.StudyPlanRepository;

@ExtendWith(MockitoExtension.class)
class StudyPlanServiceTest {

    private static final String EMAIL = "plan-owner@example.com";

    @Mock private AppUserRepository appUserRepository;
    @Mock private StudyPlanRepository studyPlanRepository;

    private StudyPlanService service;
    private AppUser user;

    @BeforeEach
    void setUp() {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(EMAIL, null, List.of()));
        service = new StudyPlanService(appUserRepository, studyPlanRepository);
        user = new AppUser("Student", EMAIL, "encoded-password");
    }

    @AfterEach
    void clearContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void savesReviewedPlanAndAllSessionsForAuthenticatedOwner() {
        when(appUserRepository.findByEmail(EMAIL)).thenReturn(Optional.of(user));
        when(studyPlanRepository.save(any())).thenAnswer(invocation -> {
            StudyPlan plan = invocation.getArgument(0);
            ReflectionTestUtils.setField(plan, "id", 11L);
            ReflectionTestUtils.setField(plan, "createdAt", Instant.parse("2026-12-26T10:00:00Z"));
            return plan;
        });

        var response = service.save(request(session("17:00", "18:00", "Java — Collections", "Review maps")));

        assertEquals(11L, response.id());
        assertEquals(1, response.sessions().size());
        assertEquals("Java — Collections", response.sessions().getFirst().topicName());
        ArgumentCaptor<StudyPlan> planCaptor = ArgumentCaptor.forClass(StudyPlan.class);
        verify(studyPlanRepository).save(planCaptor.capture());
        assertEquals(user, planCaptor.getValue().getUser());
        assertEquals(1, planCaptor.getValue().getSessions().size());
        assertEquals(planCaptor.getValue(), planCaptor.getValue().getSessions().getFirst().getStudyPlan());
    }

    @Test
    void listsAndReadsOnlyPlansReturnedByOwnerScopedRepositoryMethods() {
        StudyPlan plan = plan(12L);
        when(studyPlanRepository.findByUserEmailOrderByCreatedAtDesc(EMAIL)).thenReturn(List.of(plan));
        when(studyPlanRepository.findByIdAndUserEmail(12L, EMAIL)).thenReturn(Optional.of(plan));

        assertEquals(12L, service.listMine().getFirst().id());
        assertEquals(12L, service.getMine(12L).id());

        verify(studyPlanRepository).findByUserEmailOrderByCreatedAtDesc(EMAIL);
        verify(studyPlanRepository).findByIdAndUserEmail(12L, EMAIL);
    }

    @Test
    void missingOrNonOwnedPlanReturnsNotFoundAndIsNotDeleted() {
        when(studyPlanRepository.findByIdAndUserEmail(99L, EMAIL)).thenReturn(Optional.empty());

        assertThrows(StudyPlanNotFoundException.class, () -> service.getMine(99L));
        assertThrows(StudyPlanNotFoundException.class, () -> service.deleteMine(99L));

        verify(studyPlanRepository, never()).delete(any(StudyPlan.class));
    }

    @Test
    void refusesToSaveOverlappingSessions() {
        assertThrows(InvalidStudyPlanException.class, () -> service.save(request(
                session("17:00", "18:00", "Java — Collections", "Review maps"),
                session("17:30", "18:30", "Java — Collections", "Practice sets"))));

        verify(studyPlanRepository, never()).save(any());
    }

    @Test
    void deletesAnOwnedPlan() {
        StudyPlan plan = plan(13L);
        when(studyPlanRepository.findByIdAndUserEmail(13L, EMAIL)).thenReturn(Optional.of(plan));

        service.deleteMine(13L);

        verify(studyPlanRepository).delete(plan);
    }

    private StudyPlan plan(long id) {
        StudyPlan plan = new StudyPlan();
        plan.setUser(user);
        plan.setExamDate(LocalDate.now().plusDays(10));
        ReflectionTestUtils.setField(plan, "id", id);
        ReflectionTestUtils.setField(plan, "createdAt", Instant.parse("2026-12-26T10:00:00Z"));
        return plan;
    }

    private StudyPlanSaveRequest request(StudyPlanSessionData... sessions) {
        return new StudyPlanSaveRequest(LocalDate.now().plusDays(10), List.of(sessions));
    }

    private StudyPlanSessionData session(String start, String end, String topicName, String goal) {
        return new StudyPlanSessionData(LocalDate.now().plusDays(2),
                LocalTime.parse(start), LocalTime.parse(end), topicName, goal);
    }
}
