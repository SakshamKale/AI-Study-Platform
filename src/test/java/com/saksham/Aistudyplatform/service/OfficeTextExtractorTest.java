package com.saksham.Aistudyplatform.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import org.junit.jupiter.api.Test;

import com.saksham.Aistudyplatform.dto.SyllabusPageResponse;
import com.saksham.Aistudyplatform.exception.SyllabusExtractionException;

class OfficeTextExtractorTest {

    private final OfficeTextExtractor extractor = new OfficeTextExtractor();

    @Test
    void extractsWordParagraphs() throws Exception {
        byte[] docx = zip("word/document.xml", """
                <w:document><w:body>
                  <w:p><w:r><w:t>Unit 1: Introduction</w:t></w:r></w:p>
                  <w:p><w:r><w:t>Unit 2: Collections</w:t></w:r></w:p>
                </w:body></w:document>
                """);

        List<SyllabusPageResponse> pages = extractor.extract("syllabus.docx", docx);

        assertEquals(1, pages.size());
        assertTrue(pages.get(0).getText().contains("Unit 1: Introduction"));
        assertTrue(pages.get(0).getText().contains("Unit 2: Collections"));
    }

    @Test
    void extractsPowerPointSlidesAsPages() throws Exception {
        byte[] pptx = zip(
                "ppt/slides/slide1.xml", "<p:sld><a:t>Week 1 overview</a:t></p:sld>",
                "ppt/slides/slide2.xml", "<p:sld><a:t>Week 2 overview</a:t></p:sld>");

        List<SyllabusPageResponse> pages = extractor.extract("lecture.pptx", pptx);

        assertEquals(2, pages.size());
        assertEquals("Week 1 overview", pages.get(0).getText());
        assertEquals("Week 2 overview", pages.get(1).getText());
    }

    @Test
    void extractsSpreadsheetSharedStrings() throws Exception {
        byte[] xlsx = zip(
                "xl/sharedStrings.xml", "<sst><si><t>Unit 1</t></si><si><t>Intro</t></si></sst>",
                "xl/worksheets/sheet1.xml", "<worksheet><c t=\"s\"><v>0</v></c><c t=\"s\"><v>1</v></c></worksheet>");

        List<SyllabusPageResponse> pages = extractor.extract("plan.xlsx", xlsx);

        assertEquals(1, pages.size());
        assertTrue(pages.get(0).getText().contains("Unit 1"));
        assertTrue(pages.get(0).getText().contains("Intro"));
    }

    @Test
    void rejectsAnUnreadableOfficeFile() {
        assertThrows(SyllabusExtractionException.class, () -> extractor.extract("notes.docx", new byte[] {1, 2, 3}));
    }

    private byte[] zip(String... namesAndContents) throws Exception {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        try (ZipOutputStream zip = new ZipOutputStream(output)) {
            for (int index = 0; index < namesAndContents.length; index += 2) {
                zip.putNextEntry(new ZipEntry(namesAndContents[index]));
                zip.write(namesAndContents[index + 1].getBytes(StandardCharsets.UTF_8));
                zip.closeEntry();
            }
        }
        return output.toByteArray();
    }
}
