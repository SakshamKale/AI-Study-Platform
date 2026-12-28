package com.saksham.Aistudyplatform.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.saksham.Aistudyplatform.dto.MoodleImportedFileResponse;
import com.saksham.Aistudyplatform.moodle.MoodleClient;
import com.saksham.Aistudyplatform.moodle.MoodleFileSummary;
import com.saksham.Aistudyplatform.moodle.MoodleModuleSummary;
import com.saksham.Aistudyplatform.moodle.MoodleSectionSummary;

@ExtendWith(MockitoExtension.class)
class MoodleFileImportServiceTest {

    @Mock
    private MoodleClient moodleClient;

    @Mock
    private SyllabusExtractionService syllabusExtractionService;

    @Mock
    private MoodleFileStore moodleFileStore;

    private MoodleFileImportService service;

    @BeforeEach
    void setUp() {
        service = new MoodleFileImportService(
                moodleClient,
                syllabusExtractionService,
                new OfficeTextExtractor(),
                moodleFileStore,
                10_485_760);
    }

    @Test
    void importsSyllabusAndReferenceFilesWithRoles() throws Exception {
        byte[] syllabus = zipDocx("Unit 1: Introduction");
        byte[] notes = zipDocx("Lecture notes");
        when(moodleClient.downloadFile(eq("https://moodle.example.edu"), eq("token-value"), any()))
                .thenReturn(syllabus, notes);
        when(moodleFileStore.saveExtractedFile(
                eq("moodle.example.edu"), eq(12L), anyLong(), any(), any(), anyLong(), any(), any()))
                .thenAnswer(invocation -> new MoodleImportedFileResponse(
                        1L,
                        invocation.getArgument(3),
                        invocation.getArgument(6),
                        1,
                        20));

        MoodleFileImportService.MoodleFileImportResult result = service.importFiles(
                "https://moodle.example.edu",
                "token-value",
                "moodle.example.edu",
                12,
                "Java Programming",
                List.of(section(
                        fileModule(8, "Syllabus", "syllabus.docx", "https://moodle.example.edu/webservice/pluginfile.php/1/syllabus.docx?token=secret"),
                        fileModule(9, "Week 1 notes", "notes.docx", "https://moodle.example.edu/webservice/pluginfile.php/2/notes.docx"))),
                true);

        assertEquals(List.of("SYLLABUS", "REFERENCE"), result.files().stream().map(MoodleImportedFileResponse::role).toList());
        assertTrue(result.syllabusText().contains("Unit 1: Introduction"));
        assertEquals(List.of(), result.skipped());
        verify(moodleFileStore).saveExtractedFile(
                eq("moodle.example.edu"), eq(12L), eq(9L), eq("notes.docx"), any(), anyLong(), eq("REFERENCE"), any());
    }

    @Test
    void importsASupportedPdfIncludingANameWithSpaces() {
        when(moodleClient.downloadFile(eq("https://moodle.example.edu"), eq("token-value"), any()))
                .thenReturn("%PDF-1.4 notes".getBytes());
        when(syllabusExtractionService.extract(any()))
                .thenReturn(new com.saksham.Aistudyplatform.dto.SyllabusExtractionResponse(
                        "Java Practical Notes.pdf", "application/pdf", 14, 1, 20,
                        List.of(new com.saksham.Aistudyplatform.dto.SyllabusPageResponse(1, "Practical notes"))));
        when(moodleFileStore.saveExtractedFile(
                eq("moodle.example.edu"), eq(12L), eq(4L), eq("Java Practical Notes.pdf"),
                eq("application/pdf"), anyLong(), eq("REFERENCE"), any()))
                .thenReturn(new MoodleImportedFileResponse(3L, "Java Practical Notes.pdf", "REFERENCE", 1, 20));

        MoodleFileImportService.MoodleFileImportResult result = service.importFiles(
                "https://moodle.example.edu",
                "token-value",
                "moodle.example.edu",
                12,
                "Java Programming",
                List.of(section(fileModule(
                        4,
                        "Practicals",
                        "Java Practical Notes.pdf",
                        "https://moodle.example.edu/webservice/pluginfile.php/4/Java%20Practical%20Notes.pdf"))),
                true);

        assertEquals(List.of("Java Practical Notes.pdf"), result.files().stream().map(MoodleImportedFileResponse::fileName).toList());
        assertEquals(List.of(), result.skipped());
    }

    @Test
    void importsARepeatedPdfOnlyOnce() {
        when(moodleClient.downloadFile(eq("https://moodle.example.edu"), eq("token-value"), any()))
                .thenReturn("%PDF-1.4 notes".getBytes());
        when(syllabusExtractionService.extract(any()))
                .thenReturn(new com.saksham.Aistudyplatform.dto.SyllabusExtractionResponse(
                        "Java Practical Notes.pdf", "application/pdf", 14, 1, 20,
                        List.of(new com.saksham.Aistudyplatform.dto.SyllabusPageResponse(1, "Practical notes"))));
        when(moodleFileStore.saveExtractedFile(any(), eq(12L), anyLong(), eq("Java Practical Notes.pdf"), any(), anyLong(), any(), any()))
                .thenReturn(new MoodleImportedFileResponse(3L, "Java Practical Notes.pdf", "REFERENCE", 1, 20));

        MoodleFileImportService.MoodleFileImportResult result = service.importFiles(
                "https://moodle.example.edu",
                "token-value",
                "moodle.example.edu",
                12,
                "Java Programming",
                List.of(section(
                        fileModule(4, "Practicals", "Java Practical Notes.pdf", "https://moodle.example.edu/webservice/pluginfile.php/4/notes.pdf"),
                        fileModule(5, "Week 2", "Java Practical Notes.pdf", "https://moodle.example.edu/webservice/pluginfile.php/5/notes.pdf"))),
                true);

        assertEquals(1, result.files().size());
        verify(moodleClient).downloadFile(eq("https://moodle.example.edu"), eq("token-value"), any());
    }

    @Test
    void skipsPngAndPptFilesWithoutDownloadingThem() {
        MoodleFileImportService.MoodleFileImportResult result = service.importFiles(
                "https://moodle.example.edu",
                "token-value",
                "moodle.example.edu",
                12,
                "Java Programming",
                List.of(section(
                        fileModule(3, "Diagram", "diagram.png", "https://moodle.example.edu/webservice/pluginfile.php/3/diagram.png"),
                        fileModule(6, "Slides", "week1.ppt", "https://moodle.example.edu/webservice/pluginfile.php/6/week1.ppt"))),
                true);

        assertEquals(List.of(), result.files());
        assertEquals(List.of(), result.skipped());
        verify(moodleClient, never()).downloadFile(any(), any(), any());
    }

    @Test
    void skipsUnsupportedFilesWithoutDownloadingThem() {
        MoodleFileImportService.MoodleFileImportResult result = service.importFiles(
                "https://moodle.example.edu",
                "token-value",
                "moodle.example.edu",
                12,
                "Java Programming",
                List.of(section(fileModule(3, "Archive", "notes.zip", "https://moodle.example.edu/webservice/pluginfile.php/3/notes.zip"))),
                true);

        assertEquals(List.of(), result.files());
        assertEquals(List.of(), result.skipped());
        verify(moodleClient, never()).downloadFile(any(), any(), any());
    }

    @Test
    void readsASyllabusPageAndIgnoresSubmissionUrlsAndDefaultPages() {
        when(moodleClient.downloadFile(
                eq("https://moodle.example.edu"),
                eq("token-value"),
                eq("https://moodle.example.edu/webservice/pluginfile.php/8/mod_page/content/index.html")))
                .thenReturn("<p>Unit 1: Introduction</p><p>Unit 2: Collections</p>".getBytes());
        when(moodleFileStore.saveExtractedFile(
                eq("moodle.example.edu"), eq(12L), eq(8L), eq("index.html"),
                eq("text/html"), anyLong(), eq("SYLLABUS"), any()))
                .thenReturn(new MoodleImportedFileResponse(4L, "index.html", "SYLLABUS", 1, 40));

        MoodleFileImportService.MoodleFileImportResult result = service.importFiles(
                "https://moodle.example.edu",
                "token-value",
                "moodle.example.edu",
                12,
                "Java Practical",
                List.of(section(
                        new MoodleModuleSummary(
                                8,
                                "Course Syllabus",
                                "page",
                                "",
                                "",
                                List.of(new MoodleFileSummary(
                                        "index.html",
                                        "https://moodle.example.edu/webservice/pluginfile.php/8/mod_page/content/index.html",
                                        80,
                                        "text/html"))),
                        new MoodleModuleSummary(
                                9,
                                "Submit practical URL",
                                "url",
                                "",
                                "https://forms.example.edu/submit",
                                List.of()),
                        new MoodleModuleSummary(
                                10,
                                "Announcements",
                                "forum",
                                "",
                                "",
                                List.of()),
                        new MoodleModuleSummary(
                                11,
                                "Welcome",
                                "page",
                                "",
                                "",
                                List.of(new MoodleFileSummary(
                                        "index.html",
                                        "https://moodle.example.edu/webservice/pluginfile.php/11/mod_page/content/index.html",
                                        40,
                                        "text/html"))))),
                true);

        assertEquals(List.of("index.html"), result.files().stream().map(MoodleImportedFileResponse::fileName).toList());
        assertTrue(result.syllabusText().contains("Unit 1: Introduction"));
        assertEquals(List.of(), result.skipped());
        verify(moodleClient).downloadFile(
                eq("https://moodle.example.edu"),
                eq("token-value"),
                eq("https://moodle.example.edu/webservice/pluginfile.php/8/mod_page/content/index.html"));
        verify(moodleClient, never()).downloadFile(
                eq("https://moodle.example.edu"),
                eq("token-value"),
                eq("https://moodle.example.edu/webservice/pluginfile.php/11/mod_page/content/index.html"));
    }

    @Test
    void continuesImportWithoutReportingAFailedFile() throws Exception {
        when(moodleClient.downloadFile(
                eq("https://moodle.example.edu"),
                eq("token-value"),
                eq("https://moodle.example.edu/webservice/pluginfile.php/8/Practical%20no%208.pdf")))
                .thenThrow(new RuntimeException("download failed"));
        when(moodleClient.downloadFile(
                eq("https://moodle.example.edu"),
                eq("token-value"),
                eq("https://moodle.example.edu/webservice/pluginfile.php/9/notes.docx")))
                .thenReturn(zipDocx("Lecture notes"));
        when(moodleFileStore.saveExtractedFile(
                eq("moodle.example.edu"), eq(12L), eq(9L), eq("notes.docx"), any(), anyLong(), eq("REFERENCE"), any()))
                .thenReturn(new MoodleImportedFileResponse(5L, "notes.docx", "REFERENCE", 1, 20));

        MoodleFileImportService.MoodleFileImportResult result = service.importFiles(
                "https://moodle.example.edu",
                "token-value",
                "moodle.example.edu",
                12,
                "Problem-Solving Using OOP(Java)",
                List.of(section(
                        fileModule(
                                8,
                                "Practical 8",
                                "Practical no 8.pdf",
                                "https://moodle.example.edu/webservice/pluginfile.php/8/Practical%20no%208.pdf"),
                        fileModule(
                                9,
                                "Week 1 notes",
                                "notes.docx",
                                "https://moodle.example.edu/webservice/pluginfile.php/9/notes.docx"))),
                true);

        assertEquals(List.of("notes.docx"), result.files().stream().map(MoodleImportedFileResponse::fileName).toList());
        assertEquals(List.of(), result.skipped());
    }

    @Test
    void skipsDefaulterListsWithoutReportingAnError() throws Exception {
        byte[] notes = zipDocx("Lecture notes");
        byte[] defaulters = zipDocx("Computer Graphics Defaulter List Division A");
        when(moodleClient.downloadFile(eq("https://moodle.example.edu"), eq("token-value"), any()))
                .thenReturn(notes, defaulters);
        when(moodleFileStore.saveExtractedFile(
                eq("moodle.example.edu"), eq(12L), eq(9L), eq("notes.docx"), any(), anyLong(), eq("REFERENCE"), any()))
                .thenReturn(new MoodleImportedFileResponse(5L, "notes.docx", "REFERENCE", 1, 20));

        MoodleFileImportService.MoodleFileImportResult result = service.importFiles(
                "https://moodle.example.edu",
                "token-value",
                "moodle.example.edu",
                12,
                "Computer Graphics",
                List.of(section(
                        fileModule(9, "Week 1 notes", "notes.docx", "https://moodle.example.edu/webservice/pluginfile.php/9/notes.docx"),
                        fileModule(10, "Defaulter List", "CG_Div_A.docx", "https://moodle.example.edu/webservice/pluginfile.php/10/CG_Div_A.docx"))),
                true);

        assertEquals(List.of("notes.docx"), result.files().stream().map(MoodleImportedFileResponse::fileName).toList());
        assertEquals(List.of(), result.skipped());
        verify(moodleFileStore, never()).saveExtractedFile(
                eq("moodle.example.edu"), eq(12L), eq(10L), eq("CG_Div_A.docx"), any(), anyLong(), any(), any());
    }

    @Test
    void reportsWhenFileDownloadsAreDisabled() {
        MoodleFileImportService.MoodleFileImportResult result = service.importFiles(
                "https://moodle.example.edu",
                "token-value",
                "moodle.example.edu",
                12,
                "Java Programming",
                List.of(),
                false);

        assertTrue(result.skipped().get(0).contains("file downloads are not enabled"));
        verify(moodleClient, never()).downloadFile(any(), any(), any());
    }

    private MoodleSectionSummary section(MoodleModuleSummary... modules) {
        return new MoodleSectionSummary(1, 1, "Resources", "", List.of(modules));
    }

    private MoodleModuleSummary fileModule(long id, String name, String fileName, String fileUrl) {
        return new MoodleModuleSummary(
                id,
                name,
                "resource",
                "",
                "",
                List.of(new MoodleFileSummary(fileName, fileUrl, 100, "application/octet-stream")));
    }

    private byte[] zipDocx(String text) throws Exception {
        java.io.ByteArrayOutputStream output = new java.io.ByteArrayOutputStream();
        try (java.util.zip.ZipOutputStream zip = new java.util.zip.ZipOutputStream(output)) {
            zip.putNextEntry(new java.util.zip.ZipEntry("word/document.xml"));
            zip.write(("<w:document><w:p><w:r><w:t>" + text + "</w:t></w:r></w:p></w:document>")
                    .getBytes(java.nio.charset.StandardCharsets.UTF_8));
            zip.closeEntry();
        }
        return output.toByteArray();
    }
}
