package com.saksham.Aistudyplatform.dto;

import java.time.Instant;

public record QuizAttemptSummary(Long id, int correctCount, int questionCount, Instant submittedAt) { }
