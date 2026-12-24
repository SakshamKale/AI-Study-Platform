package com.saksham.Aistudyplatform.service;

import java.util.List;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import com.saksham.Aistudyplatform.dto.SyllabusDocumentResponse;
import com.saksham.Aistudyplatform.dto.SyllabusExtractionResponse;
import com.saksham.Aistudyplatform.dto.SyllabusPageResponse;
import com.saksham.Aistudyplatform.entity.AppUser;
import com.saksham.Aistudyplatform.entity.SyllabusDocument;
import com.saksham.Aistudyplatform.entity.SyllabusPage;
import com.saksham.Aistudyplatform.exception.SyllabusNotFoundException;
import com.saksham.Aistudyplatform.repository.AppUserRepository;
import com.saksham.Aistudyplatform.repository.SyllabusDocumentRepository;

@Service
public class SyllabusDocumentService {

    private final SyllabusExtractionService syllabusExtractionService;
    private final SyllabusChunkingService syllabusChunkingService;
    private final SyllabusDocumentRepository syllabusDocumentRepository;
    private final AppUserRepository appUserRepository;

    public SyllabusDocumentService(
            SyllabusExtractionService syllabusExtractionService,
            SyllabusChunkingService syllabusChunkingService,
            SyllabusDocumentRepository syllabusDocumentRepository,
            AppUserRepository appUserRepository) {
        this.syllabusExtractionService = syllabusExtractionService;
        this.syllabusChunkingService = syllabusChunkingService;
        this.syllabusDocumentRepository = syllabusDocumentRepository;
        this.appUserRepository = appUserRepository;
    }

    @Transactional
    public SyllabusDocumentResponse create(MultipartFile file) {
        String email = authenticatedEmail();
        SyllabusExtractionResponse extraction = syllabusExtractionService.extract(file);
        AppUser user = appUserRepository.findByEmail(email)
                .orElseThrow(() -> new IllegalStateException("Authenticated user not found"));

        SyllabusDocument document = new SyllabusDocument();
        document.setUser(user);
        document.setFileName(extraction.getFileName());
        document.setContentType(extraction.getContentType());
        document.setSizeBytes(extraction.getSizeBytes());
        document.setPageCount(extraction.getPageCount());
        document.setCharacterCount(extraction.getCharacterCount());

        for (SyllabusPageResponse pageResponse : extraction.getPages()) {
            SyllabusPage page = new SyllabusPage();
            page.setPageNumber(pageResponse.getPageNumber());
            page.setText(pageResponse.getText());
            document.addPage(page);
        }

        for (var chunk : syllabusChunkingService.chunkPages(document.getPages())) {
            document.addChunk(chunk);
        }

        return toResponse(syllabusDocumentRepository.save(document));
    }

    @Transactional(readOnly = true)
    public SyllabusDocumentResponse getById(Long id) {
        String email = authenticatedEmail();
        SyllabusDocument document = syllabusDocumentRepository.findByIdAndUserEmail(id, email)
                .orElseThrow(() -> new SyllabusNotFoundException(id));

        return toResponse(document);
    }

    private String authenticatedEmail() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        return authentication.getName();
    }

    private SyllabusDocumentResponse toResponse(SyllabusDocument document) {
        List<SyllabusPageResponse> pages = document.getPages().stream()
                .map(page -> new SyllabusPageResponse(page.getPageNumber(), page.getText()))
                .toList();

        return new SyllabusDocumentResponse(
                document.getId(),
                document.getFileName(),
                document.getContentType(),
                document.getSizeBytes(),
                document.getPageCount(),
                document.getCharacterCount(),
                document.getCreatedAt(),
                document.getUpdatedAt(),
                pages);
    }
}
