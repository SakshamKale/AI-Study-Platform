package com.saksham.Aistudyplatform.dto;

public class SyllabusUploadResponse {

    private final String fileName;
    private final String contentType;
    private final long sizeBytes;
    private final boolean valid;

    public SyllabusUploadResponse(String fileName, String contentType, long sizeBytes, boolean valid) {
        this.fileName = fileName;
        this.contentType = contentType;
        this.sizeBytes = sizeBytes;
        this.valid = valid;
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

    public boolean isValid() {
        return valid;
    }
}
