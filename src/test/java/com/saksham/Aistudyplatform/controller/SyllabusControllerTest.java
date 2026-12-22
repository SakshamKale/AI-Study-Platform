package com.saksham.Aistudyplatform.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import com.saksham.Aistudyplatform.dto.SyllabusUploadResponse;
import com.saksham.Aistudyplatform.dto.SyllabusExtractionResponse;
import com.saksham.Aistudyplatform.dto.SyllabusPageResponse;
import com.saksham.Aistudyplatform.exception.GlobalExceptionHandler;
import com.saksham.Aistudyplatform.dto.SyllabusDocumentResponse;
import com.saksham.Aistudyplatform.dto.SyllabusTopicSuggestion;
import com.saksham.Aistudyplatform.dto.SyllabusTopicSuggestionRequest;
import com.saksham.Aistudyplatform.dto.SyllabusTopicSuggestionResponse;
import com.saksham.Aistudyplatform.service.SyllabusDocumentService;
import com.saksham.Aistudyplatform.service.SyllabusExtractionService;
import com.saksham.Aistudyplatform.service.SyllabusTopicSuggestionService;
import com.saksham.Aistudyplatform.service.SyllabusUploadService;

@ExtendWith(MockitoExtension.class)
class SyllabusControllerTest {

    @Mock
    private SyllabusUploadService syllabusUploadService;

    @Mock
    private SyllabusExtractionService syllabusExtractionService;

    @Mock
    private SyllabusDocumentService syllabusDocumentService;

    @Mock
    private SyllabusTopicSuggestionService syllabusTopicSuggestionService;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders
                .standaloneSetup(new SyllabusController(
                        syllabusUploadService,
                        syllabusExtractionService,
                        syllabusDocumentService,
                        syllabusTopicSuggestionService))
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void uploadReturnsValidatedFileMetadata() throws Exception {
        MockMultipartFile file = new MockMultipartFile(
                "file",
                "java.pdf",
                "application/pdf",
                "%PDF-1.7".getBytes());
        when(syllabusUploadService.validate(any())).thenReturn(
                new SyllabusUploadResponse("java.pdf", "application/pdf", 8, true));

        mockMvc.perform(multipart("/api/syllabi/upload").file(file))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fileName").value("java.pdf"))
                .andExpect(jsonPath("$.contentType").value("application/pdf"))
                .andExpect(jsonPath("$.sizeBytes").value(8))
                .andExpect(jsonPath("$.valid").value(true));
    }

    @Test
    void extractReturnsPageAwareText() throws Exception {
        MockMultipartFile file = new MockMultipartFile(
                "file",
                "java.pdf",
                "application/pdf",
                "%PDF-1.7".getBytes());
        when(syllabusExtractionService.extract(any())).thenReturn(
                new SyllabusExtractionResponse(
                        "java.pdf",
                        "application/pdf",
                        8,
                        1,
                        11,
                        java.util.List.of(new SyllabusPageResponse(1, "Inheritance"))));

        mockMvc.perform(multipart("/api/syllabi/extract").file(file))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.pageCount").value(1))
                .andExpect(jsonPath("$.characterCount").value(11))
                .andExpect(jsonPath("$.pages[0].pageNumber").value(1))
                .andExpect(jsonPath("$.pages[0].text").value("Inheritance"));
    }

    @Test
    void createPersistsAndReturnsDocumentMetadata() throws Exception {
        MockMultipartFile file = new MockMultipartFile(
                "file",
                "java.pdf",
                "application/pdf",
                "%PDF-1.7".getBytes());
        when(syllabusDocumentService.create(any())).thenReturn(
                new SyllabusDocumentResponse(
                        7L,
                        "java.pdf",
                        "application/pdf",
                        8,
                        1,
                        11,
                        java.time.Instant.parse("2026-12-22T10:00:00Z"),
                        java.time.Instant.parse("2026-12-22T10:00:00Z"),
                        java.util.List.of(new SyllabusPageResponse(1, "Inheritance"))));

        mockMvc.perform(multipart("/api/syllabi").file(file))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(7))
                .andExpect(jsonPath("$.pageCount").value(1))
                .andExpect(jsonPath("$.pages[0].text").value("Inheritance"));
    }

    @Test
    void getReturnsOwnedDocument() throws Exception {
        when(syllabusDocumentService.getById(7L)).thenReturn(
                new SyllabusDocumentResponse(
                        7L,
                        "java.pdf",
                        "application/pdf",
                        8,
                        1,
                        11,
                        java.time.Instant.parse("2026-12-22T10:00:00Z"),
                        java.time.Instant.parse("2026-12-22T10:00:00Z"),
                        java.util.List.of(new SyllabusPageResponse(1, "Inheritance"))));

        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                        .get("/api/syllabi/{id}", 7L))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(7))
                .andExpect(jsonPath("$.pages[0].pageNumber").value(1));
    }

    @Test
    void suggestTopicsReturnsTemporarySuggestions() throws Exception {
        when(syllabusTopicSuggestionService.suggest(eq(7L), any(SyllabusTopicSuggestionRequest.class)))
                .thenReturn(new SyllabusTopicSuggestionResponse(
                        7L,
                        "Java",
                        java.util.List.of(new SyllabusTopicSuggestion("Inheritance", java.util.List.of(2)))));

        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                        .post("/api/syllabi/{id}/suggest-topics", 7L)
                        .contentType(org.springframework.http.MediaType.APPLICATION_JSON)
                        .content("{\"subject\":\"Java\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.documentId").value(7))
                .andExpect(jsonPath("$.subject").value("Java"))
                .andExpect(jsonPath("$.suggestions[0].topic").value("Inheritance"))
                .andExpect(jsonPath("$.suggestions[0].pageNumbers[0]").value(2));
    }

    @Test
    void blankSubjectIsRejectedBeforeCallingService() throws Exception {
        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                        .post("/api/syllabi/{id}/suggest-topics", 7L)
                        .contentType(org.springframework.http.MediaType.APPLICATION_JSON)
                        .content("{\"subject\":\"   \"}"))
                .andExpect(status().isBadRequest());
    }
}
