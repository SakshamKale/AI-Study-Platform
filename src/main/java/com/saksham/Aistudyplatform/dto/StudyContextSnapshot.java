package com.saksham.Aistudyplatform.dto;

import java.util.List;

public record StudyContextSnapshot(
        List<StudyTopicContext> topics,
        List<StudySyllabusContext> syllabi,
        List<StudyQuizPerformanceContext> quizAttempts) {
}
