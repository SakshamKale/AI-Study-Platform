package com.saksham.Aistudyplatform.moodle;

public record MoodleFileSummary(
        String fileName,
        String fileUrl,
        long fileSize,
        String mimeType) {
}
