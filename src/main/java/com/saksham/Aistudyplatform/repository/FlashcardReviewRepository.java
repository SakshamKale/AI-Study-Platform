package com.saksham.Aistudyplatform.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.saksham.Aistudyplatform.entity.FlashcardReview;

public interface FlashcardReviewRepository extends JpaRepository<FlashcardReview, Long> {
    List<FlashcardReview> findByFlashcardIdAndUserEmailOrderByReviewedAtDesc(Long flashcardId, String email);
    void deleteByFlashcardIdAndUserEmail(Long flashcardId, String email);
    void deleteByFlashcardTopicIdAndUserEmail(Long topicId, String email);
}
