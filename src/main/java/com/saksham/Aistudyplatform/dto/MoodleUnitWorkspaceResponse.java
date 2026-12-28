package com.saksham.Aistudyplatform.dto;

import java.util.List;

public record MoodleUnitWorkspaceResponse(
        long topicId,
        String subject,
        String unitName,
        List<String> listedTopics,
        List<MoodleImportedFileResponse> files) {
}
