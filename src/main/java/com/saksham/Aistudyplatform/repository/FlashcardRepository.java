package com.saksham.Aistudyplatform.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.saksham.Aistudyplatform.entity.Flashcard;

public interface FlashcardRepository extends JpaRepository<Flashcard, Long> {
    List<Flashcard> findByTopicIdAndUserEmailOrderByCreatedAtDesc(Long topicId, String email);
    Optional<Flashcard> findByIdAndUserEmail(Long id, String email);
    void deleteByIdAndUserEmail(Long id, String email);
    void deleteByTopicIdAndUserEmail(Long topicId, String email);
}
