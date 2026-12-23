package com.saksham.Aistudyplatform.ai;

import com.saksham.Aistudyplatform.dto.GeneratedQuizPayload;

public interface QuizGenerator {
    GeneratedQuizPayload generate(String subject, String topic, String studyContext);
}
