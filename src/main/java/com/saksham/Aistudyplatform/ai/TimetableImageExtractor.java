package com.saksham.Aistudyplatform.ai;

import java.util.List;

import com.saksham.Aistudyplatform.dto.GeneratedPlannerInputPayload;
import com.saksham.Aistudyplatform.dto.StudyTopicContext;

public interface TimetableImageExtractor {

    GeneratedPlannerInputPayload extract(
            String freeTimeText,
            byte[] imageBytes,
            String mimeType,
            List<StudyTopicContext> ownedTopics);
}
