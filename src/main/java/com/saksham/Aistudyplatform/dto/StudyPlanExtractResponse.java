package com.saksham.Aistudyplatform.dto;

import java.util.List;

public record StudyPlanExtractResponse(
        List<GeneratedPlannerExam> exams,
        List<GeneratedPlannerAvailability> weeklyAvailability,
        List<String> issues) {
}
