package com.saksham.Aistudyplatform.exception;

public class FlashcardNotFoundException extends RuntimeException {
    public FlashcardNotFoundException(Long id) { super("Flashcard not found: " + id); }
}
