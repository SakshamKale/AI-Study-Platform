package com.saksham.Aistudyplatform.dto;

import com.saksham.Aistudyplatform.entity.FlashcardReviewRating;

import jakarta.validation.constraints.NotNull;

public class FlashcardReviewRequest {
    @NotNull
    private FlashcardReviewRating rating;

    public FlashcardReviewRating getRating() { return rating; }
    public void setRating(FlashcardReviewRating rating) { this.rating = rating; }
}
