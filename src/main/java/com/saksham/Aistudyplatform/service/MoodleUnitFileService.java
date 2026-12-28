package com.saksham.Aistudyplatform.service;

import java.util.ArrayList;
import java.util.List;

import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import com.saksham.Aistudyplatform.dto.MoodleImportedFileResponse;
import com.saksham.Aistudyplatform.dto.SyllabusExtractionResponse;
import com.saksham.Aistudyplatform.dto.SyllabusPageResponse;
import com.saksham.Aistudyplatform.entity.AppUser;
import com.saksham.Aistudyplatform.entity.SyllabusChunk;
import com.saksham.Aistudyplatform.entity.SyllabusDocument;
import com.saksham.Aistudyplatform.entity.SyllabusPage;
import com.saksham.Aistudyplatform.repository.AppUserRepository;
import com.saksham.Aistudyplatform.repository.SyllabusDocumentRepository;

@Service
public class MoodleUnitFileService {

    private final MoodleUnitStudyContextStore contextStore;
    private final SyllabusExtractionService syllabusExtractionService;
    private final SyllabusChunkingService syllabusChunkingService;
    private final SyllabusDocumentRepository syllabusDocumentRepository;
    private final AppUserRepository appUserRepository;

    public MoodleUnitFileService(
            MoodleUnitStudyContextStore contextStore,
            SyllabusExtractionService syllabusExtractionService,
            SyllabusChunkingService syllabusChunkingService,
            SyllabusDocumentRepository syllabusDocumentRepository,
            AppUserRepository appUserRepository) {
        this.contextStore = contextStore;
        this.syllabusExtractionService = syllabusExtractionService;
        this.syllabusChunkingService = syllabusChunkingService;
        this.syllabusDocumentRepository = syllabusDocumentRepository;
        this.appUserRepository = appUserRepository;
    }

    @Transactional
    public MoodleImportedFileResponse upload(long topicId, MultipartFile file) {
        MoodleUnitStudyContext context = contextStore.loadOwnedUnit(topicId);
        SyllabusExtractionResponse extraction = syllabusExtractionService.extract(file);
        String email = currentEmail();
        AppUser user = appUserRepository.findByEmail(email)
                .orElseThrow(() -> new IllegalStateException("Authenticated user not found"));
        SyllabusDocument document = syllabusDocumentRepository
                .findByUserEmailAndSourceTypeAndMoodleTopicIdAndFileName(
                        email, "MOODLE", topicId, extraction.getFileName())
                .orElseGet(SyllabusDocument::new);

        List<SyllabusPage> savedPages = new ArrayList<>();
        long characterCount = 0;
        for (SyllabusPageResponse pageResponse : extraction.getPages()) {
            SyllabusPage page = new SyllabusPage();
            page.setPageNumber(pageResponse.getPageNumber());
            String text = pageResponse.getText() == null ? "" : pageResponse.getText();
            page.setText(text);
            savedPages.add(page);
            characterCount += text.length();
        }

        document.setUser(user);
        document.setFileName(extraction.getFileName());
        document.setContentType(extraction.getContentType());
        document.setSizeBytes(extraction.getSizeBytes());
        document.setPageCount(savedPages.size());
        document.setCharacterCount(characterCount);
        document.setSourceType("MOODLE");
        document.setFileRole("REFERENCE");
        document.setMoodleSiteHost(context.siteHost());
        document.setMoodleCourseId(context.moodleCourseId());
        document.setMoodleModuleId(null);
        document.setMoodleTopicId(topicId);
        document.replacePages(savedPages);
        List<SyllabusChunk> chunks = syllabusChunkingService.chunkPages(document.getPages());
        document.replaceChunks(chunks);
        SyllabusDocument saved = syllabusDocumentRepository.save(document);
        return toResponse(saved);
    }

    @Transactional(readOnly = true)
    public List<MoodleImportedFileResponse> list(long topicId) {
        contextStore.loadOwnedUnit(topicId);
        return syllabusDocumentRepository
                .findByUserEmailAndMoodleTopicIdOrderByFileNameAsc(currentEmail(), topicId)
                .stream()
                .map(this::toResponse)
                .toList();
    }

    private MoodleImportedFileResponse toResponse(SyllabusDocument document) {
        return new MoodleImportedFileResponse(
                document.getId(),
                document.getFileName(),
                document.getFileRole(),
                document.getPageCount(),
                document.getCharacterCount());
    }

    private String currentEmail() {
        return SecurityContextHolder.getContext().getAuthentication().getName();
    }
}
