package com.saksham.Aistudyplatform.dto;

import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public class GeneratedFlashcardsPayload {
    @NotEmpty
    @Size(min = FlashcardValidationConstants.GENERATED_MIN,
            max = FlashcardValidationConstants.GENERATED_MAX)
    private List<@NotNull @Valid FlashcardRequest> flashcards;

    public List<FlashcardRequest> getFlashcards() { return flashcards; }
    public void setFlashcards(List<FlashcardRequest> flashcards) { this.flashcards = flashcards; }
}
