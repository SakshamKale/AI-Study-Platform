package com.saksham.Aistudyplatform.dto;

import java.time.Instant;

public record FlashcardResponse(Long id, Long topicId, String front, String back,
        Instant createdAt, Instant updatedAt) { }
