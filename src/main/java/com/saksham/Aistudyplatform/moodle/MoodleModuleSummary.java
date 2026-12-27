package com.saksham.Aistudyplatform.moodle;

import java.util.List;

public record MoodleModuleSummary(
        long id,
        String name,
        String moduleType,
        String description,
        String resourceUrl,
        List<MoodleFileSummary> files) {

    public MoodleModuleSummary(
            long id,
            String name,
            String moduleType,
            String description,
            String resourceUrl) {
        this(id, name, moduleType, description, resourceUrl, List.of());
    }
}
