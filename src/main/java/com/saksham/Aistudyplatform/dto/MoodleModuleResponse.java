package com.saksham.Aistudyplatform.dto;

public record MoodleModuleResponse(
        long moodleModuleId,
        String name,
        String moduleType,
        String description,
        String resourceUrl) {
}
