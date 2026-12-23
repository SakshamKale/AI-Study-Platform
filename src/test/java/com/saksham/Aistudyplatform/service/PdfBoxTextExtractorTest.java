package com.saksham.Aistudyplatform.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.List;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.apache.pdfbox.pdmodel.encryption.AccessPermission;
import org.apache.pdfbox.pdmodel.encryption.StandardProtectionPolicy;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;

import com.saksham.Aistudyplatform.dto.SyllabusPageResponse;
import com.saksham.Aistudyplatform.exception.SyllabusExtractionException;

class PdfBoxTextExtractorTest {

    private final PdfBoxTextExtractor extractor = new PdfBoxTextExtractor();

    @Test
    void extractsTextAndPreservesPageNumbers() throws IOException {
        MockMultipartFile file = new MockMultipartFile(
                "file",
                "java.pdf",
                "application/pdf",
                pdfWithText(List.of("Classes", "Inheritance")));

        List<SyllabusPageResponse> pages = extractor.extract(file, 100);

        assertEquals(2, pages.size());
        assertEquals(1, pages.get(0).getPageNumber());
        assertEquals(2, pages.get(1).getPageNumber());
        assertTrue(pages.get(0).getText().contains("Classes"));
        assertTrue(pages.get(1).getText().contains("Inheritance"));
    }

    @Test
    void rejectsPageLimitBeforeExtractingPageText() throws IOException {
        MockMultipartFile file = new MockMultipartFile(
                "file", "many-pages.pdf", "application/pdf", pdfWithBlankPages(101));

        var exception = assertThrows(
                SyllabusExtractionException.class, () -> extractor.extract(file, 100));

        assertTrue(exception.getMessage().contains("Maximum allowed is 100"));
    }

    @Test
    void acceptsEncryptedPdfThatOpensWithEmptyUserPassword() throws IOException {
        MockMultipartFile file = new MockMultipartFile(
                "file", "restricted.pdf", "application/pdf", encryptedPdfBytes(""));

        List<SyllabusPageResponse> pages = extractor.extract(file, 100);

        assertEquals(1, pages.size());
        assertTrue(pages.get(0).getText().contains("Readable text"));
    }

    @Test
    void rejectsPdfThatRequiresPassword() throws IOException {
        MockMultipartFile file = new MockMultipartFile(
                "file", "protected.pdf", "application/pdf", encryptedPdfBytes("user-secret"));

        assertThrows(SyllabusExtractionException.class, () -> extractor.extract(file, 100));
    }

    private byte[] pdfWithBlankPages(int pageCount) throws IOException {
        try (PDDocument document = new PDDocument();
                ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            for (int index = 0; index < pageCount; index++) {
                document.addPage(new PDPage());
            }
            document.save(output);
            return output.toByteArray();
        }
    }

    private byte[] encryptedPdfBytes(String userPassword) throws IOException {
        try (PDDocument document = new PDDocument();
                ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            PDPage page = new PDPage();
            document.addPage(page);
            PDType1Font font = new PDType1Font(Standard14Fonts.FontName.HELVETICA);
            try (PDPageContentStream content = new PDPageContentStream(document, page)) {
                content.beginText();
                content.setFont(font, 12);
                content.newLineAtOffset(72, 720);
                content.showText("Readable text");
                content.endText();
            }
            AccessPermission permission = new AccessPermission();
            permission.setCanPrint(false);
            StandardProtectionPolicy policy = new StandardProtectionPolicy("owner-secret", userPassword, permission);
            policy.setEncryptionKeyLength(128);
            document.protect(policy);
            document.save(output);
            return output.toByteArray();
        }
    }

    private byte[] pdfWithText(List<String> pageTexts) throws IOException {
        try (PDDocument document = new PDDocument();
                ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            PDType1Font font = new PDType1Font(Standard14Fonts.FontName.HELVETICA);

            for (String pageText : pageTexts) {
                PDPage page = new PDPage();
                document.addPage(page);
                try (PDPageContentStream content = new PDPageContentStream(document, page)) {
                    content.beginText();
                    content.setFont(font, 12);
                    content.newLineAtOffset(72, 720);
                    content.showText(pageText);
                    content.endText();
                }
            }

            document.save(output);
            return output.toByteArray();
        }
    }
}
