package com.saksham.Aistudyplatform.service;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import com.saksham.Aistudyplatform.ai.PdfPageOcrExtractor;
import com.saksham.Aistudyplatform.dto.SyllabusExtractionResponse;
import com.saksham.Aistudyplatform.dto.SyllabusPageResponse;
import com.saksham.Aistudyplatform.dto.SyllabusUploadResponse;
import com.saksham.Aistudyplatform.exception.SyllabusExtractionException;

@Service
public class SyllabusExtractionService {

    private static final int MIN_READABLE_CHARACTERS = 5;

    private final SyllabusUploadService syllabusUploadService;
    private final PdfTextExtractor pdfTextExtractor;
    private final PdfPageOcrExtractor pdfPageOcrExtractor;
    private final int maxPages;
    private final long maxTextCharacters;
    private final int minPageTextCharacters;
    private final int maxOcrPages;

    public SyllabusExtractionService(
            SyllabusUploadService syllabusUploadService,
            PdfTextExtractor pdfTextExtractor,
            int maxPages,
            long maxTextCharacters) {
        this(syllabusUploadService, pdfTextExtractor, null, maxPages, maxTextCharacters, 20, 15);
    }

    @Autowired
    public SyllabusExtractionService(
            SyllabusUploadService syllabusUploadService,
            PdfTextExtractor pdfTextExtractor,
            PdfPageOcrExtractor pdfPageOcrExtractor,
            @Value("${syllabus.extraction.max-pages:100}") int maxPages,
            @Value("${syllabus.extraction.max-text-characters:200000}") long maxTextCharacters,
            @Value("${syllabus.ocr.min-page-text-characters:20}") int minPageTextCharacters,
            @Value("${syllabus.ocr.max-pages:15}") int maxOcrPages) {
        if (maxPages <= 0 || maxTextCharacters <= 0 || minPageTextCharacters <= 0 || maxOcrPages <= 0) {
            throw new IllegalArgumentException("Syllabus extraction limits must be positive");
        }
        this.syllabusUploadService = syllabusUploadService;
        this.pdfTextExtractor = pdfTextExtractor;
        this.pdfPageOcrExtractor = pdfPageOcrExtractor;
        this.maxPages = maxPages;
        this.maxTextCharacters = maxTextCharacters;
        this.minPageTextCharacters = minPageTextCharacters;
        this.maxOcrPages = maxOcrPages;
    }

    public SyllabusExtractionResponse extract(MultipartFile file) {
        SyllabusUploadResponse upload = syllabusUploadService.validate(file);
        List<SyllabusPageResponse> pages = new ArrayList<>(pdfTextExtractor.extract(file));

        if (pages.isEmpty()) {
            throw new SyllabusExtractionException("The PDF does not contain any pages");
        }
        if (pages.size() > maxPages) {
            throw new SyllabusExtractionException(
                    "The PDF has too many pages. Maximum allowed is " + maxPages);
        }

        pages = applyOcrFallbackIfNeeded(file, pages);

        long characterCount = pages.stream()
                .mapToLong(page -> safeText(page).length())
                .sum();

        if (characterCount > maxTextCharacters) {
            throw new SyllabusExtractionException(
                    "The extracted PDF text is too large. Maximum allowed is "
                            + maxTextCharacters + " characters");
        }

        long readableCharacterCount = pages.stream()
                .mapToLong(page -> countNonWhitespace(safeText(page)))
                .sum();
        if (readableCharacterCount < MIN_READABLE_CHARACTERS) {
            throw new SyllabusExtractionException(
                    "No selectable or readable text was found in this PDF");
        }

        return new SyllabusExtractionResponse(
                upload.getFileName(),
                upload.getContentType(),
                upload.getSizeBytes(),
                pages.size(),
                characterCount,
                pages);
    }

    private List<SyllabusPageResponse> applyOcrFallbackIfNeeded(
            MultipartFile file,
            List<SyllabusPageResponse> pages) {
        if (pdfPageOcrExtractor == null) {
            return pages;
        }

        List<Integer> lowTextPages = pages.stream()
                .filter(page -> countNonWhitespace(safeText(page)) < minPageTextCharacters)
                .map(SyllabusPageResponse::getPageNumber)
                .toList();
        if (lowTextPages.isEmpty()) {
            return pages;
        }

        long totalReadableCharacters = pages.stream()
                .mapToLong(page -> countNonWhitespace(safeText(page)))
                .sum();
        if (lowTextPages.size() > maxOcrPages && totalReadableCharacters < minPageTextCharacters) {
            throw new SyllabusExtractionException(
                    "Scanned PDFs are limited to " + maxOcrPages + " pages");
        }

        List<Integer> pagesToOcr = lowTextPages.stream()
                .limit(maxOcrPages)
                .toList();
        Map<Integer, String> ocrTextByPage = pdfPageOcrExtractor.extractText(file, pagesToOcr).stream()
                .filter(page -> countNonWhitespace(safeText(page)) > 0)
                .collect(Collectors.toMap(
                        SyllabusPageResponse::getPageNumber,
                        SyllabusPageResponse::getText,
                        (first, second) -> first + "\n" + second));
        if (ocrTextByPage.isEmpty()) {
            return pages;
        }

        return pages.stream()
                .map(page -> {
                    String ocrText = ocrTextByPage.get(page.getPageNumber());
                    if (ocrText == null) {
                        return page;
                    }
                    return new SyllabusPageResponse(page.getPageNumber(), ocrText);
                })
                .toList();
    }

    private String safeText(SyllabusPageResponse page) {
        return page.getText() == null ? "" : page.getText();
    }

    private long countNonWhitespace(String text) {
        return text.chars().filter(ch -> !Character.isWhitespace(ch)).count();
    }
}
