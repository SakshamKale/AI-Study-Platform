package com.saksham.Aistudyplatform.dto;

import java.util.List;

public record MoodleImportJobResponse(
        long id,
        String status,
        int progressPercent,
        int completedCourses,
        int totalCourses,
        String currentStep,
        int importedCount,
        List<String> skipped,
        String errorMessage) {
}
