package com.saksham.Aistudyplatform.dto;

import java.time.Instant;
import java.util.List;

public class SyllabusDocumentResponse {

    private final Long id;
    private final String fileName;
    private final String contentType;
    private final long sizeBytes;
    private final int pageCount;
    private final long characterCount;
    private final Instant createdAt;
    private final Instant updatedAt;
    private final List<SyllabusPageResponse> pages;

    public SyllabusDocumentResponse(
            Long id,
            String fileName,
            String contentType,
            long sizeBytes,
            int pageCount,
            long characterCount,
            Instant createdAt,
            Instant updatedAt,
            List<SyllabusPageResponse> pages) {
        this.id = id;
        this.fileName = fileName;
        this.contentType = contentType;
        this.sizeBytes = sizeBytes;
        this.pageCount = pageCount;
        this.characterCount = characterCount;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
        this.pages = List.copyOf(pages);
    }

    public Long getId() {
        return id;
    }

    public String getFileName() {
        return fileName;
    }

    public String getContentType() {
        return contentType;
    }

    public long getSizeBytes() {
        return sizeBytes;
    }

    public int getPageCount() {
        return pageCount;
    }

    public long getCharacterCount() {
        return characterCount;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public List<SyllabusPageResponse> getPages() {
        return pages;
    }
}
