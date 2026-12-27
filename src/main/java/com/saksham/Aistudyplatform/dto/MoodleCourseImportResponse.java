package com.saksham.Aistudyplatform.dto;

import java.util.List;

public record MoodleCourseImportResponse(
        List<MoodleCourseResponse> courses,
        List<String> skipped) {
}
