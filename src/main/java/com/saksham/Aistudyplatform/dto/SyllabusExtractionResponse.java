package com.saksham.Aistudyplatform.dto;

import java.util.List;

public class SyllabusExtractionResponse {

    private final String fileName;
    private final String contentType;
    private final long sizeBytes;
    private final int pageCount;
    private final long characterCount;
    private final List<SyllabusPageResponse> pages;

    public SyllabusExtractionResponse(
            String fileName,
            String contentType,
            long sizeBytes,
            int pageCount,
            long characterCount,
            List<SyllabusPageResponse> pages) {
        this.fileName = fileName;
        this.contentType = contentType;
        this.sizeBytes = sizeBytes;
        this.pageCount = pageCount;
        this.characterCount = characterCount;
        this.pages = List.copyOf(pages);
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

    public List<SyllabusPageResponse> getPages() {
        return pages;
    }
}
