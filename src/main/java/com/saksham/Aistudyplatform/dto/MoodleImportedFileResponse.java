package com.saksham.Aistudyplatform.dto;

public record MoodleImportedFileResponse(
        String fileName,
        String role,
        int pageCount,
        long characterCount) {
}
