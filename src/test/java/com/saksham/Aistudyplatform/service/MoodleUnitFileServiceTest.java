package com.saksham.Aistudyplatform.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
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
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import com.saksham.Aistudyplatform.dto.SyllabusExtractionResponse;
import com.saksham.Aistudyplatform.dto.SyllabusPageResponse;
import com.saksham.Aistudyplatform.entity.AppUser;
import com.saksham.Aistudyplatform.entity.SyllabusDocument;
import com.saksham.Aistudyplatform.exception.TopicNotFoundException;
import com.saksham.Aistudyplatform.repository.AppUserRepository;
import com.saksham.Aistudyplatform.repository.SyllabusDocumentRepository;

@ExtendWith(MockitoExtension.class)
class MoodleUnitFileServiceTest {

    private static final String EMAIL = "student@example.com";

    @Mock private MoodleUnitStudyContextStore contextStore;
    @Mock private SyllabusExtractionService syllabusExtractionService;
    @Mock private SyllabusDocumentRepository syllabusDocumentRepository;
    @Mock private AppUserRepository appUserRepository;

    private MoodleUnitFileService service;

    @BeforeEach
    void setUp() {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(EMAIL, null, List.of()));
        service = new MoodleUnitFileService(
                contextStore,
                syllabusExtractionService,
                new SyllabusChunkingService(),
                syllabusDocumentRepository,
                appUserRepository);
    }

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void savesAnUploadedPdfAgainstTheOwnedUnit() {
        when(contextStore.loadOwnedUnit(21L)).thenReturn(new MoodleUnitStudyContext(
                21L, "Java Programming", "Introduction", "moodle.example.edu", 12L, "Unit 1"));
        MockMultipartFile file = new MockMultipartFile(
                "file", "week1.pdf", "application/pdf", new byte[] {1, 2, 3});
        when(syllabusExtractionService.extract(file)).thenReturn(new SyllabusExtractionResponse(
                "week1.pdf", "application/pdf", 3, 1, 12,
                List.of(new SyllabusPageResponse(1, "Array notes"))));
        when(appUserRepository.findByEmail(EMAIL)).thenReturn(Optional.of(new AppUser()));
        when(syllabusDocumentRepository.findByUserEmailAndSourceTypeAndMoodleTopicIdAndFileName(
                EMAIL, "MOODLE", 21L, "week1.pdf")).thenReturn(Optional.empty());
        when(syllabusDocumentRepository.save(any(SyllabusDocument.class))).thenAnswer(invocation -> {
            SyllabusDocument document = invocation.getArgument(0);
            document.setCharacterCount(document.getCharacterCount());
            return document;
        });

        var saved = service.upload(21L, file);

        assertEquals("week1.pdf", saved.fileName());
        ArgumentCaptor<SyllabusDocument> document = ArgumentCaptor.forClass(SyllabusDocument.class);
        verify(syllabusDocumentRepository).save(document.capture());
        assertEquals(21L, document.getValue().getMoodleTopicId());
        assertEquals("REFERENCE", document.getValue().getFileRole());
        assertEquals(12L, document.getValue().getMoodleCourseId());
    }

    @Test
    void missingOrForeignUnitDoesNotExtractThePdf() {
        when(contextStore.loadOwnedUnit(99L)).thenThrow(new TopicNotFoundException(99L));
        MockMultipartFile file = new MockMultipartFile(
                "file", "week1.pdf", "application/pdf", new byte[] {1, 2, 3});

        assertThrows(TopicNotFoundException.class, () -> service.upload(99L, file));
        verify(syllabusExtractionService, never()).extract(any());
    }
}
