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
import com.saksham.Aistudyplatform.exception.SyllabusNotFoundException;
import com.saksham.Aistudyplatform.repository.AppUserRepository;
import com.saksham.Aistudyplatform.repository.SyllabusDocumentRepository;

@ExtendWith(MockitoExtension.class)
class SyllabusDocumentServiceTest {

    private static final String USER_EMAIL = "student@example.com";

    @Mock
    private SyllabusExtractionService syllabusExtractionService;

    private final SyllabusChunkingService syllabusChunkingService = new SyllabusChunkingService();

    @Mock
    private SyllabusDocumentRepository syllabusDocumentRepository;

    @Mock
    private AppUserRepository appUserRepository;

    private SyllabusDocumentService syllabusDocumentService;

    @BeforeEach
    void setUp() {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(USER_EMAIL, null, List.of()));
        syllabusDocumentService = new SyllabusDocumentService(
                syllabusExtractionService,
                syllabusChunkingService,
                syllabusDocumentRepository,
                appUserRepository);
    }

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void createSavesDocumentAndAllExtractedPagesForAuthenticatedUser() {
        MockMultipartFile file = pdfFile();
        AppUser user = new AppUser("Student", USER_EMAIL, "encoded-password");
        when(syllabusExtractionService.extract(file)).thenReturn(extraction());
        when(appUserRepository.findByEmail(USER_EMAIL)).thenReturn(Optional.of(user));
        when(syllabusDocumentRepository.save(any(SyllabusDocument.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        var response = syllabusDocumentService.create(file);

        assertEquals("java.pdf", response.getFileName());
        assertEquals(2, response.getPages().size());
        ArgumentCaptor<SyllabusDocument> savedDocument = ArgumentCaptor.forClass(SyllabusDocument.class);
        verify(syllabusDocumentRepository).save(savedDocument.capture());
        assertEquals(user, savedDocument.getValue().getUser());
        assertEquals(2, savedDocument.getValue().getPages().size());
        assertEquals(savedDocument.getValue(), savedDocument.getValue().getPages().get(0).getDocument());
        assertEquals(2, savedDocument.getValue().getChunks().size());
        assertEquals(1, savedDocument.getValue().getChunks().get(0).getPageNumber());
        assertEquals(0, savedDocument.getValue().getChunks().get(0).getChunkIndex());
        assertEquals(savedDocument.getValue(), savedDocument.getValue().getChunks().get(0).getDocument());
    }

    @Test
    void getByIdReturnsOnlyTheAuthenticatedUsersDocument() {
        SyllabusDocument document = documentWithPage();
        when(syllabusDocumentRepository.findByIdAndUserEmail(7L, USER_EMAIL))
                .thenReturn(Optional.of(document));

        var response = syllabusDocumentService.getById(7L);

        assertEquals("java.pdf", response.getFileName());
        assertEquals(1, response.getPages().size());
        verify(syllabusDocumentRepository).findByIdAndUserEmail(7L, USER_EMAIL);
    }

    @Test
    void getByIdRejectsMissingOrNonOwnedDocument() {
        when(syllabusDocumentRepository.findByIdAndUserEmail(99L, USER_EMAIL))
                .thenReturn(Optional.empty());

        assertThrows(SyllabusNotFoundException.class,
                () -> syllabusDocumentService.getById(99L));
        verify(syllabusDocumentRepository).findByIdAndUserEmail(99L, USER_EMAIL);
    }

    @Test
    void extractionFailurePreventsAnyDatabaseSave() {
        MockMultipartFile file = pdfFile();
        when(syllabusExtractionService.extract(file))
                .thenThrow(new RuntimeException("extraction failed"));

        assertThrows(RuntimeException.class, () -> syllabusDocumentService.create(file));
        verify(appUserRepository, never()).findByEmail(any());
        verify(syllabusDocumentRepository, never()).save(any(SyllabusDocument.class));
    }

    private SyllabusExtractionResponse extraction() {
        return new SyllabusExtractionResponse(
                "java.pdf",
                "application/pdf",
                8,
                2,
                18,
                List.of(
                        new SyllabusPageResponse(1, "Classes"),
                        new SyllabusPageResponse(2, "Inheritance")));
    }

    private SyllabusDocument documentWithPage() {
        SyllabusDocument document = new SyllabusDocument();
        document.setFileName("java.pdf");
        document.setContentType("application/pdf");
        document.setSizeBytes(8);
        document.setPageCount(1);
        document.setCharacterCount(11);
        var page = new com.saksham.Aistudyplatform.entity.SyllabusPage();
        page.setPageNumber(1);
        page.setText("Inheritance");
        document.addPage(page);
        return document;
    }

    private MockMultipartFile pdfFile() {
        return new MockMultipartFile("file", "java.pdf", "application/pdf", "%PDF-1.7".getBytes());
    }
}
