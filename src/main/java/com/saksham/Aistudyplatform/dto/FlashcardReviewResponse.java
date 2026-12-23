package com.saksham.Aistudyplatform.dto;

import java.time.Instant;

import com.saksham.Aistudyplatform.entity.FlashcardReviewRating;

public record FlashcardReviewResponse(Long id, Long flashcardId,
        FlashcardReviewRating rating, Instant reviewedAt) { }
