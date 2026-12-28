package com.saksham.Aistudyplatform.service;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.core.context.SecurityContextHolder;

import com.saksham.Aistudyplatform.dto.MoodleCourseImportResponse;
import com.saksham.Aistudyplatform.exception.MoodleUnavailableException;

@ExtendWith(MockitoExtension.class)
class MoodleImportJobRunnerTest {

    @Mock
    private MoodleCourseImportService moodleCourseImportService;

    @Mock
    private MoodleImportJobStore moodleImportJobStore;

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void completesTheJobAndDiscardsTheToken() {
        MoodleImportTokenHolder tokenHolder = new MoodleImportTokenHolder();
        tokenHolder.put(5L, "secret-token");
        MoodleImportJobRunner runner = new MoodleImportJobRunner(
                moodleCourseImportService, moodleImportJobStore, tokenHolder);
        when(moodleCourseImportService.importCourses(any(), any()))
                .thenReturn(new MoodleCourseImportResponse(List.of(), List.of("notes.zip skipped")));

        runner.run(5L, "student@example.com", "https://moodle.example.edu");

        verify(moodleImportJobStore).markRunning(5L);
        verify(moodleImportJobStore).markCompleted(5L, 0, List.of("notes.zip skipped"));
        assertFalse(tokenHolder.contains(5L));
        assertNull(SecurityContextHolder.getContext().getAuthentication());
    }

    @Test
    void failedImportDiscardsTheToken() {
        MoodleImportTokenHolder tokenHolder = new MoodleImportTokenHolder();
        tokenHolder.put(5L, "secret-token");
        MoodleImportJobRunner runner = new MoodleImportJobRunner(
                moodleCourseImportService, moodleImportJobStore, tokenHolder);
        when(moodleCourseImportService.importCourses(any(), any()))
                .thenThrow(new MoodleUnavailableException("Moodle could not be reached"));

        runner.run(5L, "student@example.com", "https://moodle.example.edu");

        verify(moodleImportJobStore).markFailed(eq(5L), eq("Moodle could not be reached"));
        assertFalse(tokenHolder.contains(5L));
    }

    @Test
    void missingTokenMarksTheJobInterrupted() {
        MoodleImportTokenHolder tokenHolder = new MoodleImportTokenHolder();
        MoodleImportJobRunner runner = new MoodleImportJobRunner(
                moodleCourseImportService, moodleImportJobStore, tokenHolder);

        runner.run(5L, "student@example.com", "https://moodle.example.edu");

        verify(moodleImportJobStore).markInterrupted(5L);
        assertFalse(tokenHolder.contains(5L));
    }
}
