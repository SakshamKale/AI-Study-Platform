package com.saksham.Aistudyplatform.dto;

import java.time.Instant;
import java.util.List;

public record QuizAttemptResponse(Long id, Long quizId, int correctCount,
        int questionCount, Instant submittedAt, List<AnswerResult> answers) {
    public record AnswerResult(Long questionId, int selectedOptionIndex,
            int correctOptionIndex, boolean correct, String explanation) { }
}
