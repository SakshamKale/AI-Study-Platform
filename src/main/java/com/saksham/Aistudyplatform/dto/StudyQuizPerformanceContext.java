package com.saksham.Aistudyplatform.dto;

import java.time.Instant;

public record StudyQuizPerformanceContext(
        Long quizId,
        String subject,
        String topic,
        int correctCount,
        int questionCount,
        Instant submittedAt) {
}
