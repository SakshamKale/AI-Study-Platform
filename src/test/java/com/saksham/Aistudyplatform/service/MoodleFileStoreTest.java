package com.saksham.Aistudyplatform.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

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

import com.saksham.Aistudyplatform.dto.SyllabusPageResponse;
import com.saksham.Aistudyplatform.entity.AppUser;
import com.saksham.Aistudyplatform.entity.SyllabusDocument;
import com.saksham.Aistudyplatform.repository.AppUserRepository;
import com.saksham.Aistudyplatform.repository.SyllabusDocumentRepository;

@ExtendWith(MockitoExtension.class)
class MoodleFileStoreTest {

    private static final String EMAIL = "student@example.com";

    @Mock
    private SyllabusDocumentRepository syllabusDocumentRepository;

    @Mock
    private AppUserRepository appUserRepository;

    private MoodleFileStore store;

    @BeforeEach
    void setUp() {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(EMAIL, null, List.of()));
        store = new MoodleFileStore(syllabusDocumentRepository, appUserRepository, new SyllabusChunkingService());
    }

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void chunksReferenceFilesAndLeavesSyllabusFilesUnchunked() {
        AppUser user = new AppUser();
        user.setEmail(EMAIL);
        when(appUserRepository.findByEmail(EMAIL)).thenReturn(Optional.of(user));
        when(syllabusDocumentRepository
                .findByUserEmailAndSourceTypeAndMoodleSiteHostAndMoodleCourseIdAndMoodleModuleIdAndFileName(
                        EMAIL, "MOODLE", "moodle.example.edu", 12L, 9L, "notes.pdf"))
                .thenReturn(Optional.empty());
        when(syllabusDocumentRepository.save(any(SyllabusDocument.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        store.saveExtractedFile(
                "moodle.example.edu",
                12,
                9,
                "notes.pdf",
                "application/pdf",
                100,
                "REFERENCE",
                List.of(new SyllabusPageResponse(1, "Reference lecture text")));

        ArgumentCaptor<SyllabusDocument> captor = ArgumentCaptor.forClass(SyllabusDocument.class);
        org.mockito.Mockito.verify(syllabusDocumentRepository).save(captor.capture());
        assertEquals("REFERENCE", captor.getValue().getFileRole());
        assertEquals("MOODLE", captor.getValue().getSourceType());
        assertTrue(captor.getValue().getChunks().size() >= 1);
    }

    @Test
    void repeatImportReusesTheExistingMoodleFile() {
        AppUser user = new AppUser();
        user.setEmail(EMAIL);
        SyllabusDocument existing = new SyllabusDocument();
        existing.setUser(user);
        existing.setFileName("notes.pdf");
        when(appUserRepository.findByEmail(EMAIL)).thenReturn(Optional.of(user));
        when(syllabusDocumentRepository
                .findByUserEmailAndSourceTypeAndMoodleSiteHostAndMoodleCourseIdAndMoodleModuleIdAndFileName(
                        EMAIL, "MOODLE", "moodle.example.edu", 12L, 9L, "notes.pdf"))
                .thenReturn(Optional.of(existing));
        when(syllabusDocumentRepository.save(existing)).thenReturn(existing);

        store.saveExtractedFile(
                "moodle.example.edu",
                12,
                9,
                "notes.pdf",
                "application/pdf",
                120,
                "REFERENCE",
                List.of(new SyllabusPageResponse(1, "Updated notes")));

        assertEquals(1, existing.getPages().size());
        assertEquals("Updated notes", existing.getPages().get(0).getText());
        assertEquals(120, existing.getSizeBytes());
    }
}
