package com.saksham.Aistudyplatform.entity;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

@Entity
@Table(name = "flashcard_reviews")
public class FlashcardReview {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "flashcard_id", nullable = false)
    private Flashcard flashcard;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private AppUser user;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private FlashcardReviewRating rating;

    @Column(nullable = false)
    private Instant reviewedAt;

    @PrePersist
    void onCreate() { reviewedAt = Instant.now(); }

    public Long getId() { return id; }
    public Flashcard getFlashcard() { return flashcard; }
    public void setFlashcard(Flashcard flashcard) { this.flashcard = flashcard; }
    public AppUser getUser() { return user; }
    public void setUser(AppUser user) { this.user = user; }
    public FlashcardReviewRating getRating() { return rating; }
    public void setRating(FlashcardReviewRating rating) { this.rating = rating; }
    public Instant getReviewedAt() { return reviewedAt; }
}
