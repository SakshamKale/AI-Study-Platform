package com.saksham.Aistudyplatform.moodle;

public record MoodleModuleSummary(
        long id,
        String name,
        String moduleType,
        String description,
        String resourceUrl) {
}
