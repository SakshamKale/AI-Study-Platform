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
        assertEquals(
                List.of("Java Programming: notes.zip is not a supported PDF or Office file."),
                result.skipped());
        verify(moodleClient, never()).downloadFile(any(), any(), any());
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
