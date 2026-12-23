package com.saksham.Aistudyplatform.service;

import java.util.List;

import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.saksham.Aistudyplatform.dto.FlashcardRequest;
import com.saksham.Aistudyplatform.dto.FlashcardResponse;
import com.saksham.Aistudyplatform.dto.FlashcardReviewRequest;
import com.saksham.Aistudyplatform.dto.FlashcardReviewResponse;
import com.saksham.Aistudyplatform.dto.GeneratedFlashcardsPayload;
import com.saksham.Aistudyplatform.entity.Flashcard;
import com.saksham.Aistudyplatform.entity.FlashcardReview;
import com.saksham.Aistudyplatform.entity.Topic;
import com.saksham.Aistudyplatform.exception.FlashcardNotFoundException;
import com.saksham.Aistudyplatform.exception.TopicNotFoundException;
import com.saksham.Aistudyplatform.repository.FlashcardRepository;
import com.saksham.Aistudyplatform.repository.FlashcardReviewRepository;
import com.saksham.Aistudyplatform.repository.TopicRepository;

@Service
public class FlashcardService {
    private final TopicRepository topicRepository;
    private final FlashcardRepository flashcardRepository;
    private final FlashcardReviewRepository reviewRepository;

    public FlashcardService(TopicRepository topicRepository, FlashcardRepository flashcardRepository,
            FlashcardReviewRepository reviewRepository) {
        this.topicRepository = topicRepository;
        this.flashcardRepository = flashcardRepository;
        this.reviewRepository = reviewRepository;
    }

    @Transactional
    public FlashcardResponse create(Long topicId, FlashcardRequest request) {
        Topic topic = ownedTopic(topicId);
        Flashcard flashcard = new Flashcard();
        flashcard.setTopic(topic);
        flashcard.setUser(topic.getUser());
        apply(flashcard, request);
        return response(flashcardRepository.save(flashcard));
    }

    @Transactional
    public List<FlashcardResponse> saveGeneratedFlashcards(
            Long topicId, String ownerEmail, GeneratedFlashcardsPayload payload) {
        Topic topic = topicRepository.findByIdAndUserEmail(topicId, ownerEmail)
                .orElseThrow(() -> new TopicNotFoundException(topicId));
        List<Flashcard> cards = payload.getFlashcards().stream().map(request -> {
            Flashcard flashcard = new Flashcard();
            flashcard.setTopic(topic);
            flashcard.setUser(topic.getUser());
            apply(flashcard, request);
            return flashcard;
        }).toList();
        return flashcardRepository.saveAll(cards).stream().map(this::response).toList();
    }

    @Transactional(readOnly = true)
    public List<FlashcardResponse> listByTopic(Long topicId) {
        ownedTopic(topicId);
        return flashcardRepository.findByTopicIdAndUserEmailOrderByCreatedAtDesc(topicId, email())
                .stream().map(this::response).toList();
    }

    @Transactional(readOnly = true)
    public FlashcardResponse get(Long flashcardId) {
        return response(ownedFlashcard(flashcardId));
    }

    @Transactional
    public FlashcardResponse update(Long flashcardId, FlashcardRequest request) {
        Flashcard flashcard = ownedFlashcard(flashcardId);
        apply(flashcard, request);
        return response(flashcardRepository.save(flashcard));
    }

    @Transactional
    public void delete(Long flashcardId) {
        Flashcard flashcard = ownedFlashcard(flashcardId);
        reviewRepository.deleteByFlashcardIdAndUserEmail(flashcardId, email());
        flashcardRepository.delete(flashcard);
    }

    @Transactional
    public FlashcardReviewResponse review(Long flashcardId, FlashcardReviewRequest request) {
        Flashcard flashcard = ownedFlashcard(flashcardId);
        FlashcardReview review = new FlashcardReview();
        review.setFlashcard(flashcard);
        review.setUser(flashcard.getUser());
        review.setRating(request.getRating());
        return reviewResponse(reviewRepository.save(review));
    }

    @Transactional(readOnly = true)
    public List<FlashcardReviewResponse> reviewHistory(Long flashcardId) {
        ownedFlashcard(flashcardId);
        return reviewRepository.findByFlashcardIdAndUserEmailOrderByReviewedAtDesc(flashcardId, email())
                .stream().map(this::reviewResponse).toList();
    }

    @Transactional
    void deleteFlashcardsForTopic(Long topicId, String ownerEmail) {
        reviewRepository.deleteByFlashcardTopicIdAndUserEmail(topicId, ownerEmail);
        flashcardRepository.deleteByTopicIdAndUserEmail(topicId, ownerEmail);
    }

    private Topic ownedTopic(Long topicId) {
        return topicRepository.findByIdAndUserEmail(topicId, email())
                .orElseThrow(() -> new TopicNotFoundException(topicId));
    }

    private Flashcard ownedFlashcard(Long flashcardId) {
        return flashcardRepository.findByIdAndUserEmail(flashcardId, email())
                .orElseThrow(() -> new FlashcardNotFoundException(flashcardId));
    }

    private String email() {
        return SecurityContextHolder.getContext().getAuthentication().getName();
    }

    private void apply(Flashcard flashcard, FlashcardRequest request) {
        flashcard.setFront(request.getFront().trim());
        flashcard.setBack(request.getBack().trim());
    }

    private FlashcardResponse response(Flashcard flashcard) {
        return new FlashcardResponse(flashcard.getId(), flashcard.getTopic().getId(), flashcard.getFront(),
                flashcard.getBack(), flashcard.getCreatedAt(), flashcard.getUpdatedAt());
    }

    private FlashcardReviewResponse reviewResponse(FlashcardReview review) {
        return new FlashcardReviewResponse(review.getId(), review.getFlashcard().getId(),
                review.getRating(), review.getReviewedAt());
    }
}
