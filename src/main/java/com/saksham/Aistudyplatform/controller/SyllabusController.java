package com.saksham.Aistudyplatform.controller;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import jakarta.validation.Valid;

import com.saksham.Aistudyplatform.dto.SyllabusUploadResponse;
import com.saksham.Aistudyplatform.dto.SyllabusDocumentResponse;
import com.saksham.Aistudyplatform.dto.SyllabusExtractionResponse;
import com.saksham.Aistudyplatform.dto.SyllabusTopicSuggestionRequest;
import com.saksham.Aistudyplatform.dto.SyllabusTopicSuggestionResponse;
import com.saksham.Aistudyplatform.dto.SyllabusChatRequest;
import com.saksham.Aistudyplatform.dto.SyllabusChatResponse;
import com.saksham.Aistudyplatform.service.SyllabusChatService;
import com.saksham.Aistudyplatform.service.SyllabusDocumentService;
import com.saksham.Aistudyplatform.service.SyllabusExtractionService;
import com.saksham.Aistudyplatform.service.SyllabusTopicSuggestionService;
import com.saksham.Aistudyplatform.service.SyllabusUploadService;

@RestController
@RequestMapping("/api/syllabi")
public class SyllabusController {

    private final SyllabusUploadService syllabusUploadService;
    private final SyllabusExtractionService syllabusExtractionService;
    private final SyllabusDocumentService syllabusDocumentService;
    private final SyllabusTopicSuggestionService syllabusTopicSuggestionService;
    private final SyllabusChatService syllabusChatService;

    public SyllabusController(
            SyllabusUploadService syllabusUploadService,
            SyllabusExtractionService syllabusExtractionService,
            SyllabusDocumentService syllabusDocumentService,
            SyllabusTopicSuggestionService syllabusTopicSuggestionService,
            SyllabusChatService syllabusChatService) {
        this.syllabusUploadService = syllabusUploadService;
        this.syllabusExtractionService = syllabusExtractionService;
        this.syllabusDocumentService = syllabusDocumentService;
        this.syllabusTopicSuggestionService = syllabusTopicSuggestionService;
        this.syllabusChatService = syllabusChatService;
    }

    @PostMapping(value = "/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public SyllabusUploadResponse upload(@RequestPart("file") MultipartFile file) {
        return syllabusUploadService.validate(file);
    }

    @PostMapping(value = "/extract", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public SyllabusExtractionResponse extract(@RequestPart("file") MultipartFile file) {
        return syllabusExtractionService.extract(file);
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public SyllabusDocumentResponse create(@RequestPart("file") MultipartFile file) {
        return syllabusDocumentService.create(file);
    }

    @GetMapping("/{id}")
    public SyllabusDocumentResponse getById(@PathVariable Long id) {
        return syllabusDocumentService.getById(id);
    }

    @PostMapping(value = "/{id}/suggest-topics", consumes = MediaType.APPLICATION_JSON_VALUE)
    public SyllabusTopicSuggestionResponse suggestTopics(
            @PathVariable Long id,
            @Valid @RequestBody SyllabusTopicSuggestionRequest request) {
        return syllabusTopicSuggestionService.suggest(id, request);
    }

    @PostMapping(value = "/{id}/chat", consumes = MediaType.APPLICATION_JSON_VALUE)
    public SyllabusChatResponse chat(
            @PathVariable Long id,
            @Valid @RequestBody SyllabusChatRequest request) {
        return syllabusChatService.ask(id, request);
    }

    @PostMapping(value = "/chat", consumes = MediaType.APPLICATION_JSON_VALUE)
    public SyllabusChatResponse chatAcrossSavedPdfs(@Valid @RequestBody SyllabusChatRequest request) {
        return syllabusChatService.askAcrossAllDocuments(request);
    }
}
