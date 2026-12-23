package com.saksham.Aistudyplatform.controller;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.saksham.Aistudyplatform.dto.FlashcardRequest;
import com.saksham.Aistudyplatform.dto.FlashcardResponse;
import com.saksham.Aistudyplatform.dto.FlashcardReviewRequest;
import com.saksham.Aistudyplatform.dto.FlashcardReviewResponse;
import com.saksham.Aistudyplatform.service.FlashcardService;
import com.saksham.Aistudyplatform.service.FlashcardGenerationService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api")
public class FlashcardController {
    private final FlashcardService flashcardService;
    private final FlashcardGenerationService generationService;

    public FlashcardController(FlashcardService flashcardService, FlashcardGenerationService generationService) {
        this.flashcardService = flashcardService;
        this.generationService = generationService;
    }

    @PostMapping("/topics/{topicId}/flashcards")
    @ResponseStatus(HttpStatus.CREATED)
    public FlashcardResponse create(@PathVariable Long topicId, @Valid @RequestBody FlashcardRequest request) {
        return flashcardService.create(topicId, request);
    }

    @GetMapping("/topics/{topicId}/flashcards")
    public List<FlashcardResponse> listByTopic(@PathVariable Long topicId) {
        return flashcardService.listByTopic(topicId);
    }

    @PostMapping("/topics/{topicId}/flashcards/generate")
    @ResponseStatus(HttpStatus.CREATED)
    public List<FlashcardResponse> generate(@PathVariable Long topicId) {
        return generationService.generate(topicId);
    }

    @GetMapping("/flashcards/{flashcardId}")
    public FlashcardResponse get(@PathVariable Long flashcardId) {
        return flashcardService.get(flashcardId);
    }

    @PutMapping("/flashcards/{flashcardId}")
    public FlashcardResponse update(@PathVariable Long flashcardId,
            @Valid @RequestBody FlashcardRequest request) {
        return flashcardService.update(flashcardId, request);
    }

    @DeleteMapping("/flashcards/{flashcardId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long flashcardId) {
        flashcardService.delete(flashcardId);
    }

    @PostMapping("/flashcards/{flashcardId}/reviews")
    @ResponseStatus(HttpStatus.CREATED)
    public FlashcardReviewResponse review(@PathVariable Long flashcardId,
            @Valid @RequestBody FlashcardReviewRequest request) {
        return flashcardService.review(flashcardId, request);
    }

    @GetMapping("/flashcards/{flashcardId}/reviews")
    public List<FlashcardReviewResponse> reviewHistory(@PathVariable Long flashcardId) {
        return flashcardService.reviewHistory(flashcardId);
    }
}
