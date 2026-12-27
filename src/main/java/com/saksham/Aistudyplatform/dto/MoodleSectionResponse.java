package com.saksham.Aistudyplatform.dto;

import java.util.List;

public record MoodleSectionResponse(
        long moodleSectionId,
        int position,
        String name,
        String summary,
        List<MoodleModuleResponse> modules) {
}
