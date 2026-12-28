package com.saksham.Aistudyplatform.dto;

import java.util.List;

public record MoodleCourseResponse(
        long id,
        String siteHost,
        long moodleCourseId,
        String subjectName,
        String shortName,
        String summary,
        List<MoodleSectionResponse> sections,
        List<MoodleUnitTopicResponse> unitTopics,
        List<MoodleImportedFileResponse> files) {
}
