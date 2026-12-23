package com.saksham.Aistudyplatform.ai;

import com.saksham.Aistudyplatform.dto.GeneratedFlashcardsPayload;

public interface FlashcardGenerator {
    GeneratedFlashcardsPayload generate(String subject, String topic, String studyContext);
}
