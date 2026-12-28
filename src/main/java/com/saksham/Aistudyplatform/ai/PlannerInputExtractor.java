package com.saksham.Aistudyplatform.ai;

import java.util.List;

import com.saksham.Aistudyplatform.dto.GeneratedPlannerInputPayload;
import com.saksham.Aistudyplatform.dto.StudyTopicContext;

public interface PlannerInputExtractor {

    GeneratedPlannerInputPayload extract(
            String freeTimeText,
            String timetableText,
            List<StudyTopicContext> ownedTopics);
}
