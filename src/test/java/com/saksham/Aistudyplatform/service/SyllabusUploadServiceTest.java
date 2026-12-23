package com.saksham.Aistudyplatform.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;

import com.saksham.Aistudyplatform.dto.SyllabusUploadResponse;
import com.saksham.Aistudyplatform.exception.InvalidSyllabusFileException;

class SyllabusUploadServiceTest {

    private static final long MAX_FILE_SIZE = 10;

    private SyllabusUploadService syllabusUploadService;

    @BeforeEach
    void setUp() {
        syllabusUploadService = new SyllabusUploadService(MAX_FILE_SIZE);
    }

    @Test
    void acceptsPdfAndReturnsSafeMetadata() {
        MockMultipartFile file = new MockMultipartFile(
                "file",
                "C:\\private\\java-syllabus.pdf",
                "application/pdf",
                "%PDF-1.7".getBytes());

        SyllabusUploadResponse response = syllabusUploadService.validate(file);

        assertEquals("java-syllabus.pdf", response.getFileName());
        assertEquals("application/pdf", response.getContentType());
        assertEquals(8, response.getSizeBytes());
        assertEquals(true, response.isValid());
    }

    @Test
    void rejectsMissingOrEmptyFile() {
        MockMultipartFile file = new MockMultipartFile("file", new byte[0]);

        assertThrows(InvalidSyllabusFileException.class,
                () -> syllabusUploadService.validate(file));
    }

    @Test
    void rejectsFileWithoutPdfSignature() {
        MockMultipartFile file = new MockMultipartFile(
                "file",
                "notes.pdf",
                "application/pdf",
                "plain text".getBytes());

        assertThrows(InvalidSyllabusFileException.class,
                () -> syllabusUploadService.validate(file));
    }

    @Test
    void rejectsFileOverConfiguredSize() {
        MockMultipartFile file = new MockMultipartFile(
                "file",
                "large.pdf",
                "application/pdf",
                "%PDF-123456".getBytes());

        assertThrows(InvalidSyllabusFileException.class,
                () -> syllabusUploadService.validate(file));
    }

    @Test
    void acceptsFilenameAtDatabaseColumnLimit() {
        String fileName = "a".repeat(251) + ".pdf";
        MockMultipartFile file = new MockMultipartFile(
                "file", fileName, "application/pdf", "%PDF-1.7".getBytes());

        assertEquals(fileName, syllabusUploadService.validate(file).getFileName());
    }

    @Test
    void rejectsFilenameLongerThanDatabaseColumnLimit() {
        MockMultipartFile file = new MockMultipartFile(
                "file", "a".repeat(252) + ".pdf", "application/pdf", "%PDF-1.7".getBytes());

        var exception = assertThrows(InvalidSyllabusFileException.class,
                () -> syllabusUploadService.validate(file));
        assertEquals("The PDF filename must be 255 characters or fewer", exception.getMessage());
    }
}
