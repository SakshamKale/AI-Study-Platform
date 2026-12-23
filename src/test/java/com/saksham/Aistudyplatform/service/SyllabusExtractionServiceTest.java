package com.saksham.Aistudyplatform.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;

import com.saksham.Aistudyplatform.ai.PdfPageOcrExtractor;
import com.saksham.Aistudyplatform.dto.SyllabusPageResponse;
import com.saksham.Aistudyplatform.dto.SyllabusUploadResponse;
import com.saksham.Aistudyplatform.exception.SyllabusExtractionException;

@ExtendWith(MockitoExtension.class)
class SyllabusExtractionServiceTest {

    @Mock
    private SyllabusUploadService syllabusUploadService;

    @Mock
    private PdfTextExtractor pdfTextExtractor;

    @Mock
    private PdfPageOcrExtractor pdfPageOcrExtractor;

    private SyllabusExtractionService syllabusExtractionService;

    @BeforeEach
    void setUp() {
        syllabusExtractionService = new SyllabusExtractionService(
                syllabusUploadService,
                pdfTextExtractor,
                2,
                100);
    }

    @Test
    void returnsPageAwareExtractedTextAndMetadata() {
        MockMultipartFile file = pdfFile();
        when(syllabusUploadService.validate(file))
                .thenReturn(new SyllabusUploadResponse("java.pdf", "application/pdf", 8, true));
        when(pdfTextExtractor.extract(file, 2)).thenReturn(List.of(
                new SyllabusPageResponse(1, "Classes"),
                new SyllabusPageResponse(2, "Inheritance")));

        var response = syllabusExtractionService.extract(file);

        assertEquals("java.pdf", response.getFileName());
        assertEquals(2, response.getPageCount());
        assertEquals(18, response.getCharacterCount());
        assertEquals(2, response.getPages().size());
        assertEquals(2, response.getPages().get(1).getPageNumber());
    }

    @Test
    void rejectsExtractionWithNoSelectableText() {
        MockMultipartFile file = pdfFile();
        when(syllabusUploadService.validate(file))
                .thenReturn(new SyllabusUploadResponse("scan.pdf", "application/pdf", 8, true));
        when(pdfTextExtractor.extract(file, 2)).thenReturn(List.of(
                new SyllabusPageResponse(1, "")));

        assertThrows(SyllabusExtractionException.class,
                () -> syllabusExtractionService.extract(file));
    }

    @Test
    void rejectsDocumentsOverThePageLimit() {
        MockMultipartFile file = pdfFile();
        when(syllabusUploadService.validate(file))
                .thenReturn(new SyllabusUploadResponse("large.pdf", "application/pdf", 8, true));
        when(pdfTextExtractor.extract(file, 2)).thenReturn(List.of(
                new SyllabusPageResponse(1, "Page one"),
                new SyllabusPageResponse(2, "Page two"),
                new SyllabusPageResponse(3, "Page three")));

        assertThrows(SyllabusExtractionException.class,
                () -> syllabusExtractionService.extract(file));
    }

    @Test
    void rejectsDocumentsOverTheTextLimit() {
        MockMultipartFile file = pdfFile();
        when(syllabusUploadService.validate(file))
                .thenReturn(new SyllabusUploadResponse("large-text.pdf", "application/pdf", 8, true));
        when(pdfTextExtractor.extract(any(), org.mockito.ArgumentMatchers.anyInt())).thenReturn(List.of(
                new SyllabusPageResponse(1, "This text is longer than the configured limit")));

        SyllabusExtractionService limitedService = new SyllabusExtractionService(
                syllabusUploadService,
                pdfTextExtractor,
                2,
                10);

        assertThrows(SyllabusExtractionException.class,
                () -> limitedService.extract(file));
    }

    @Test
    void rejectsNearEmptyExtractionWhenOcrFindsNoReadableText() {
        MockMultipartFile file = pdfFile();
        when(syllabusUploadService.validate(file))
                .thenReturn(new SyllabusUploadResponse("scan.pdf", "application/pdf", 8, true));
        when(pdfTextExtractor.extract(file, 5)).thenReturn(List.of(
                new SyllabusPageResponse(1, ".")));
        when(pdfPageOcrExtractor.extractText(file, List.of(1))).thenReturn(List.of());

        SyllabusExtractionService ocrService = new SyllabusExtractionService(
                syllabusUploadService,
                pdfTextExtractor,
                pdfPageOcrExtractor,
                5,
                1000,
                20,
                5);

        assertThrows(SyllabusExtractionException.class,
                () -> ocrService.extract(file));
    }

    @Test
    void usesOcrFallbackWhenPdfHasLowSelectableText() {
        MockMultipartFile file = pdfFile();
        when(syllabusUploadService.validate(file))
                .thenReturn(new SyllabusUploadResponse("scan.pdf", "application/pdf", 8, true));
        when(pdfTextExtractor.extract(file, 5)).thenReturn(List.of(
                new SyllabusPageResponse(1, "."),
                new SyllabusPageResponse(2, "")));
        when(pdfPageOcrExtractor.extractText(file, List.of(1, 2))).thenReturn(List.of(
                new SyllabusPageResponse(1, "Unit 1 Java Basics"),
                new SyllabusPageResponse(2, "Unit 2 Collections")));

        SyllabusExtractionService ocrService = new SyllabusExtractionService(
                syllabusUploadService,
                pdfTextExtractor,
                pdfPageOcrExtractor,
                5,
                1000,
                20,
                5);

        var response = ocrService.extract(file);

        assertEquals(2, response.getPageCount());
        assertEquals("Unit 1 Java Basics", response.getPages().get(0).getText());
        assertEquals("Unit 2 Collections", response.getPages().get(1).getText());
    }

    @Test
    void rejectsMoreThanFifteenLowTextPagesEvenWhenCoverHasReadableText() {
        MockMultipartFile file = pdfFile();
        when(syllabusUploadService.validate(file))
                .thenReturn(new SyllabusUploadResponse("mixed.pdf", "application/pdf", 8, true));
        List<SyllabusPageResponse> pages = new java.util.ArrayList<>();
        pages.add(new SyllabusPageResponse(1, "Readable cover page with more than twenty characters"));
        for (int page = 2; page <= 17; page++) {
            pages.add(new SyllabusPageResponse(page, ""));
        }
        when(pdfTextExtractor.extract(file, 20)).thenReturn(pages);

        SyllabusExtractionService limitedOcrService = new SyllabusExtractionService(
                syllabusUploadService, pdfTextExtractor, pdfPageOcrExtractor, 20, 1000, 20, 15);

        assertThrows(SyllabusExtractionException.class, () -> limitedOcrService.extract(file));
        org.mockito.Mockito.verifyNoInteractions(pdfPageOcrExtractor);
    }

    @Test
    void sendsAllFifteenLowTextPagesToOcrAtTheLimit() {
        MockMultipartFile file = pdfFile();
        when(syllabusUploadService.validate(file))
                .thenReturn(new SyllabusUploadResponse("scan.pdf", "application/pdf", 8, true));
        List<SyllabusPageResponse> pages = new java.util.ArrayList<>();
        for (int page = 1; page <= 15; page++) {
            pages.add(new SyllabusPageResponse(page, ""));
        }
        List<SyllabusPageResponse> ocrPages = new java.util.ArrayList<>();
        for (int page = 1; page <= 15; page++) {
            ocrPages.add(new SyllabusPageResponse(page, "Unit " + page + " syllabus topics"));
        }
        when(pdfTextExtractor.extract(file, 20)).thenReturn(pages);
        when(pdfPageOcrExtractor.extractText(file, java.util.stream.IntStream.rangeClosed(1, 15)
                .boxed().toList())).thenReturn(ocrPages);

        SyllabusExtractionService limitedOcrService = new SyllabusExtractionService(
                syllabusUploadService, pdfTextExtractor, pdfPageOcrExtractor, 20, 1000, 20, 15);

        var response = limitedOcrService.extract(file);

        assertEquals(15, response.getPages().size());
        assertEquals("Unit 15 syllabus topics", response.getPages().get(14).getText());
    }

    private MockMultipartFile pdfFile() {
        return new MockMultipartFile("file", "java.pdf", "application/pdf", "%PDF-1.7".getBytes());
    }
}
