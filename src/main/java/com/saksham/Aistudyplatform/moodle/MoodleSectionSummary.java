package com.saksham.Aistudyplatform.moodle;

import java.util.List;

public record MoodleSectionSummary(
        long id,
        int position,
        String name,
        String summary,
        List<MoodleModuleSummary> modules) {
}
