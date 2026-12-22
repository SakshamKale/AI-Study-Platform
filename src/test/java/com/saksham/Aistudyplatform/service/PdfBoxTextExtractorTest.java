package com.saksham.Aistudyplatform.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.List;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;

import com.saksham.Aistudyplatform.dto.SyllabusPageResponse;

class PdfBoxTextExtractorTest {

    private final PdfBoxTextExtractor extractor = new PdfBoxTextExtractor();

    @Test
    void extractsTextAndPreservesPageNumbers() throws IOException {
        MockMultipartFile file = new MockMultipartFile(
                "file",
                "java.pdf",
                "application/pdf",
                pdfWithText(List.of("Classes", "Inheritance")));

        List<SyllabusPageResponse> pages = extractor.extract(file);

        assertEquals(2, pages.size());
        assertEquals(1, pages.get(0).getPageNumber());
        assertEquals(2, pages.get(1).getPageNumber());
        assertTrue(pages.get(0).getText().contains("Classes"));
        assertTrue(pages.get(1).getText().contains("Inheritance"));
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
