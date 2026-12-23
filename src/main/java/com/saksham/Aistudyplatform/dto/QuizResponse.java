package com.saksham.Aistudyplatform.dto;

import java.time.Instant;
import java.util.List;
import com.saksham.Aistudyplatform.entity.QuizSource;

public record QuizResponse(Long id, Long topicId, String title, QuizSource source, Long sourceNoteId,
        List<QuizQuestionResponse> questions, long attemptCount,
        Integer latestCorrectCount, Integer latestQuestionCount, Instant latestSubmittedAt) { }
