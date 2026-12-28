package com.saksham.Aistudyplatform.service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;

import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.saksham.Aistudyplatform.dto.MoodleImportedFileResponse;
import com.saksham.Aistudyplatform.dto.SyllabusPageResponse;
import com.saksham.Aistudyplatform.moodle.StudyMaterialClassifier;
import com.saksham.Aistudyplatform.entity.AppUser;
import com.saksham.Aistudyplatform.entity.SyllabusChunk;
import com.saksham.Aistudyplatform.entity.SyllabusDocument;
import com.saksham.Aistudyplatform.entity.SyllabusPage;
import com.saksham.Aistudyplatform.repository.AppUserRepository;
import com.saksham.Aistudyplatform.repository.SyllabusDocumentRepository;

@Service
public class MoodleFileStore {

    private final SyllabusDocumentRepository syllabusDocumentRepository;
    private final AppUserRepository appUserRepository;
    private final SyllabusChunkingService syllabusChunkingService;

    public MoodleFileStore(
            SyllabusDocumentRepository syllabusDocumentRepository,
            AppUserRepository appUserRepository,
            SyllabusChunkingService syllabusChunkingService) {
        this.syllabusDocumentRepository = syllabusDocumentRepository;
        this.appUserRepository = appUserRepository;
        this.syllabusChunkingService = syllabusChunkingService;
    }

    @Transactional
    public MoodleImportedFileResponse saveExtractedFile(
            String siteHost,
            long moodleCourseId,
            long moodleModuleId,
            String fileName,
            String contentType,
            long sizeBytes,
            String role,
            List<SyllabusPageResponse> pages) {
        String email = currentEmail();
        AppUser user = appUserRepository.findByEmail(email)
                .orElseThrow(() -> new IllegalStateException("Authenticated user not found"));
        SyllabusDocument document = syllabusDocumentRepository
                .findByUserEmailAndSourceTypeAndMoodleSiteHostAndMoodleCourseIdAndMoodleModuleIdAndFileName(
                        email, "MOODLE", siteHost, moodleCourseId, moodleModuleId, fileName)
                .orElseGet(SyllabusDocument::new);

        List<SyllabusPage> savedPages = new ArrayList<>();
        long characterCount = 0;
        for (SyllabusPageResponse pageResponse : pages) {
            SyllabusPage page = new SyllabusPage();
            page.setPageNumber(pageResponse.getPageNumber());
            String text = pageResponse.getText() == null ? "" : pageResponse.getText();
            page.setText(text);
            savedPages.add(page);
            characterCount += text.length();
        }

        document.setUser(user);
        document.setFileName(fileName);
        document.setContentType(contentType);
        document.setSizeBytes(sizeBytes);
        document.setPageCount(savedPages.size());
        document.setCharacterCount(characterCount);
        document.setSourceType("MOODLE");
        document.setFileRole(role);
        document.setMoodleSiteHost(siteHost);
        document.setMoodleCourseId(moodleCourseId);
        document.setMoodleModuleId(moodleModuleId);
        document.replacePages(savedPages);
        if ("REFERENCE".equals(role)) {
            List<SyllabusChunk> chunks = syllabusChunkingService.chunkPages(document.getPages());
            document.replaceChunks(chunks);
        } else {
            document.replaceChunks(List.of());
        }
        SyllabusDocument saved = syllabusDocumentRepository.save(document);
        return new MoodleImportedFileResponse(
                saved.getId(),
                saved.getFileName(),
                saved.getFileRole(),
                saved.getPageCount(),
                saved.getCharacterCount());
    }

    @Transactional(readOnly = true)
    public List<MoodleImportedFileResponse> listFiles(String siteHost, long moodleCourseId) {
        LinkedHashMap<String, MoodleImportedFileResponse> unique = new LinkedHashMap<>();
        for (SyllabusDocument document : syllabusDocumentRepository
                .findByUserEmailAndSourceTypeAndMoodleSiteHostAndMoodleCourseIdOrderByFileNameAsc(
                        currentEmail(), "MOODLE", siteHost, moodleCourseId)) {
            if ("IGNORED".equals(document.getFileRole())) {
                continue;
            }
            if ("REFERENCE".equals(document.getFileRole())
                    && !StudyMaterialClassifier.isLearnerUpload(document.getMoodleTopicId())
                    && StudyMaterialClassifier.isNonStudyMaterial(document.getFileName(), documentText(document))) {
                continue;
            }
            unique.putIfAbsent(document.getFileName(), new MoodleImportedFileResponse(
                    document.getId(),
                    document.getFileName(),
                    document.getFileRole(),
                    document.getPageCount(),
                    document.getCharacterCount()));
        }
        return List.copyOf(unique.values());
    }

    private String documentText(SyllabusDocument document) {
        if (document.getPages() == null || document.getPages().isEmpty()) {
            return "";
        }
        StringBuilder text = new StringBuilder();
        document.getPages().forEach(page -> {
            if (page.getText() != null && !page.getText().isBlank()) {
                if (!text.isEmpty()) {
                    text.append('\n');
                }
                text.append(page.getText());
            }
        });
        return text.toString();
    }

    private String currentEmail() {
        return SecurityContextHolder.getContext().getAuthentication().getName();
    }
}
