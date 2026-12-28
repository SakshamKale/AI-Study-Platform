package com.saksham.Aistudyplatform.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.net.InetAddress;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import com.saksham.Aistudyplatform.dto.MoodleImportJobResponse;
import com.saksham.Aistudyplatform.dto.MoodleImportStartRequest;
import com.saksham.Aistudyplatform.entity.MoodleImportJob;
import com.saksham.Aistudyplatform.exception.MoodleImportAlreadyRunningException;
import com.saksham.Aistudyplatform.exception.MoodleImportJobNotFoundException;
import com.saksham.Aistudyplatform.moodle.MoodleUrlValidator;

@ExtendWith(MockitoExtension.class)
class MoodleImportJobServiceTest {

    private static final String EMAIL = "student@example.com";

    @Mock
    private MoodleImportJobStore moodleImportJobStore;

    @Mock
    private MoodleImportJobRunner moodleImportJobRunner;

    private MoodleImportTokenHolder tokenHolder;
    private MoodleImportJobService service;

    @BeforeEach
    void setUp() throws Exception {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(EMAIL, null, List.of()));
        tokenHolder = new MoodleImportTokenHolder();
        MoodleUrlValidator validator = new MoodleUrlValidator(
                host -> new InetAddress[] {InetAddress.getByName("8.8.8.8")});
        service = new MoodleImportJobService(validator, moodleImportJobStore, tokenHolder, moodleImportJobRunner);
    }

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void startKeepsTheTokenInMemoryAndOutOfTheResponse() {
        MoodleImportJob job = new MoodleImportJob();
        job.setSiteHost("moodle.example.edu");
        setId(job, 9L);
        when(moodleImportJobStore.hasActiveJob(EMAIL)).thenReturn(false);
        when(moodleImportJobStore.create(EMAIL, "moodle.example.edu")).thenReturn(job);
        when(moodleImportJobStore.getOwned(9L, EMAIL)).thenReturn(response("QUEUED"));

        MoodleImportStartRequest request = request();
        MoodleImportJobResponse started = service.start(request);

        assertEquals("QUEUED", started.status());
        assertEquals("secret-token", tokenHolder.get(9L));
        assertEquals(null, request.getToken());
        verify(moodleImportJobRunner).run(9L, EMAIL, "https://moodle.example.edu", List.of(12L));
    }

    @Test
    void rejectsASecondImportWhileOneIsActive() {
        when(moodleImportJobStore.hasActiveJob(EMAIL)).thenReturn(true);

        assertThrows(MoodleImportAlreadyRunningException.class, () -> service.start(request()));
        verify(moodleImportJobRunner, never()).run(eq(9L), any(), any(), any());
    }

    @Test
    void marksAnActiveJobInterruptedWhenTheTokenIsGone() {
        when(moodleImportJobStore.getOwned(9L, EMAIL))
                .thenReturn(response("RUNNING"))
                .thenReturn(response("INTERRUPTED"));

        MoodleImportJobResponse status = service.get(9L);

        assertEquals("INTERRUPTED", status.status());
        verify(moodleImportJobStore).markInterrupted(9L);
    }

    @Test
    void hidesAnotherUsersJobAsNotFound() {
        when(moodleImportJobStore.getOwned(9L, EMAIL)).thenThrow(new MoodleImportJobNotFoundException(9L));

        assertThrows(MoodleImportJobNotFoundException.class, () -> service.get(9L));
        assertFalse(tokenHolder.contains(9L));
    }

    private MoodleImportJobResponse response(String status) {
        return new MoodleImportJobResponse(9L, status, 0, 0, 0, "Waiting to start", 0, List.of(), null);
    }

    private MoodleImportStartRequest request() {
        MoodleImportStartRequest request = new MoodleImportStartRequest();
        request.setSiteUrl("https://moodle.example.edu");
        request.setToken("secret-token");
        request.setCourseIds(List.of(12L));
        return request;
    }

    private void setId(MoodleImportJob job, long id) {
        try {
            var field = MoodleImportJob.class.getDeclaredField("id");
            field.setAccessible(true);
            field.set(job, id);
        } catch (ReflectiveOperationException exception) {
            throw new IllegalStateException(exception);
        }
    }
}
