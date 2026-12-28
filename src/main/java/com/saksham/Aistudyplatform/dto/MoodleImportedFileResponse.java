package com.saksham.Aistudyplatform.dto;

public record MoodleImportedFileResponse(
        Long id,
        String fileName,
        String role,
        int pageCount,
        long characterCount) {
}
