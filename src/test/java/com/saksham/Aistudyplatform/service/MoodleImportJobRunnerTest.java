package com.saksham.Aistudyplatform.service;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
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
import com.saksham.Aistudyplatform.dto.MoodleCourseResponse;
import com.saksham.Aistudyplatform.dto.MoodleImportedFileResponse;
import com.saksham.Aistudyplatform.dto.MoodleUnitTopicResponse;
import com.saksham.Aistudyplatform.exception.MoodleUnavailableException;

@ExtendWith(MockitoExtension.class)
class MoodleImportJobRunnerTest {

    @Mock
    private MoodleCourseImportService moodleCourseImportService;

    @Mock
    private MoodleUnitStudyService moodleUnitStudyService;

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
                moodleCourseImportService, moodleUnitStudyService, moodleImportJobStore, tokenHolder);
        when(moodleCourseImportService.importSelectedCourses(any(), any()))
                .thenReturn(new MoodleCourseImportResponse(
                        List.of(new MoodleCourseResponse(
                                1L, "moodle.example.edu", 12L, "Java Programming", "JAVA", "",
                                List.of(),
                                List.of(new MoodleUnitTopicResponse(21L, "Introduction")),
                                List.of(new MoodleImportedFileResponse(3L, "notes.pdf", "REFERENCE", 1, 20)))),
                        List.of("Java Programming: course contents could not be read.")));

        runner.run(5L, "student@example.com", "https://moodle.example.edu", List.of(12L));

        verify(moodleImportJobStore).markRunning(5L);
        verify(moodleUnitStudyService).generateUnitNoteIfMissing(21L);
        verify(moodleImportJobStore).markCompleted(5L, 1, List.of("Java Programming: course contents could not be read."));
        assertFalse(tokenHolder.contains(5L));
        assertNull(SecurityContextHolder.getContext().getAuthentication());
    }

    @Test
    void skipsAutomaticNotesWhenTheCourseHasNoTeacherNotes() {
        MoodleImportTokenHolder tokenHolder = new MoodleImportTokenHolder();
        tokenHolder.put(5L, "secret-token");
        MoodleImportJobRunner runner = new MoodleImportJobRunner(
                moodleCourseImportService, moodleUnitStudyService, moodleImportJobStore, tokenHolder);
        when(moodleCourseImportService.importSelectedCourses(any(), any()))
                .thenReturn(new MoodleCourseImportResponse(
                        List.of(new MoodleCourseResponse(
                                1L, "moodle.example.edu", 12L, "Java Practical", "JAVA-PR", "",
                                List.of(),
                                List.of(new MoodleUnitTopicResponse(21L, "Introduction")),
                                List.of(new MoodleImportedFileResponse(4L, "index.html", "SYLLABUS", 1, 40)))),
                        List.of()));

        runner.run(5L, "student@example.com", "https://moodle.example.edu", List.of(12L));

        verify(moodleUnitStudyService, never()).generateUnitNoteIfMissing(anyLong());
        verify(moodleImportJobStore).markCompleted(5L, 1, List.of());
        assertFalse(tokenHolder.contains(5L));
    }

    @Test
    void failedImportDiscardsTheToken() {
        MoodleImportTokenHolder tokenHolder = new MoodleImportTokenHolder();
        tokenHolder.put(5L, "secret-token");
        MoodleImportJobRunner runner = new MoodleImportJobRunner(
                moodleCourseImportService, moodleUnitStudyService, moodleImportJobStore, tokenHolder);
        when(moodleCourseImportService.importSelectedCourses(any(), any()))
                .thenThrow(new MoodleUnavailableException("Moodle could not be reached"));

        runner.run(5L, "student@example.com", "https://moodle.example.edu", List.of(12L));

        verify(moodleImportJobStore).markFailed(eq(5L), eq("Moodle could not be reached"));
        verify(moodleUnitStudyService, never()).generateUnitNoteIfMissing(anyLong());
        assertFalse(tokenHolder.contains(5L));
    }

    @Test
    void missingTokenMarksTheJobInterrupted() {
        MoodleImportTokenHolder tokenHolder = new MoodleImportTokenHolder();
        MoodleImportJobRunner runner = new MoodleImportJobRunner(
                moodleCourseImportService, moodleUnitStudyService, moodleImportJobStore, tokenHolder);

        runner.run(5L, "student@example.com", "https://moodle.example.edu", List.of(12L));

        verify(moodleImportJobStore).markInterrupted(5L);
        assertFalse(tokenHolder.contains(5L));
    }
}
