package com.saksham.Aistudyplatform.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import com.saksham.Aistudyplatform.dto.FlashcardRequest;
import com.saksham.Aistudyplatform.dto.FlashcardReviewRequest;
import com.saksham.Aistudyplatform.entity.AppUser;
import com.saksham.Aistudyplatform.entity.Flashcard;
import com.saksham.Aistudyplatform.entity.FlashcardReview;
import com.saksham.Aistudyplatform.entity.FlashcardReviewRating;
import com.saksham.Aistudyplatform.entity.Topic;
import com.saksham.Aistudyplatform.exception.FlashcardNotFoundException;
import com.saksham.Aistudyplatform.exception.TopicNotFoundException;
import com.saksham.Aistudyplatform.repository.FlashcardRepository;
import com.saksham.Aistudyplatform.repository.FlashcardReviewRepository;
import com.saksham.Aistudyplatform.repository.TopicRepository;

@ExtendWith(MockitoExtension.class)
class FlashcardServiceTest {
    private static final String EMAIL = "flashcards@example.com";

    @Mock private TopicRepository topicRepository;
    @Mock private FlashcardRepository flashcardRepository;
    @Mock private FlashcardReviewRepository reviewRepository;
    private FlashcardService service;
    private Topic topic;
    private Flashcard flashcard;

    @BeforeEach
    void setUp() {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(EMAIL, null, List.of()));
        service = new FlashcardService(topicRepository, flashcardRepository, reviewRepository);
        topic = new Topic();
        topic.setSubject("Java");
        topic.setTopic("Collections");
        topic.setUser(new AppUser("Student", EMAIL, "hash"));
        flashcard = card(topic, 4L);
    }

    @AfterEach
    void clearSecurityContext() { SecurityContextHolder.clearContext(); }

    @Test
    void createsFlashcardForOwnedTopicAndTrimsText() {
        when(topicRepository.findByIdAndUserEmail(2L, EMAIL)).thenReturn(Optional.of(topic));
        when(flashcardRepository.save(any())).thenAnswer(invocation -> {
            Flashcard saved = invocation.getArgument(0);
            org.springframework.test.util.ReflectionTestUtils.setField(saved, "id", 4L);
            return saved;
        });

        var response = service.create(2L, request("  Front  ", "  Back  "));

        assertEquals(4L, response.id());
        assertEquals("Front", response.front());
        assertEquals("Back", response.back());
        ArgumentCaptor<Flashcard> saved = ArgumentCaptor.forClass(Flashcard.class);
        verify(flashcardRepository).save(saved.capture());
        assertEquals(topic.getUser(), saved.getValue().getUser());
    }

    @Test
    void rejectsMissingOrNonOwnedTopicBeforeSaving() {
        when(topicRepository.findByIdAndUserEmail(2L, EMAIL)).thenReturn(Optional.empty());
        assertThrows(TopicNotFoundException.class, () -> service.create(2L, request("Front", "Back")));
        verifyNoInteractions(flashcardRepository, reviewRepository);
    }

    @Test
    void updatesFlashcardWithoutDeletingItsReviewHistory() {
        when(flashcardRepository.findByIdAndUserEmail(4L, EMAIL)).thenReturn(Optional.of(flashcard));
        when(flashcardRepository.save(flashcard)).thenReturn(flashcard);

        var response = service.update(4L, request("New front", "New back"));

        assertEquals("New front", response.front());
        assertEquals("New back", response.back());
        verify(flashcardRepository).save(flashcard);
        verifyNoInteractions(reviewRepository);
    }

    @Test
    void missingOrNonOwnedCardThrowsNotFound() {
        when(flashcardRepository.findByIdAndUserEmail(4L, EMAIL)).thenReturn(Optional.empty());
        assertThrows(FlashcardNotFoundException.class, () -> service.get(4L));
        assertThrows(FlashcardNotFoundException.class,
                () -> service.update(4L, request("Front", "Back")));
        assertThrows(FlashcardNotFoundException.class,
                () -> service.review(4L, review(FlashcardReviewRating.GOOD)));
        verifyNoInteractions(reviewRepository);
    }

    @Test
    void storesRatedReviewAndReturnsReviewHistory() {
        when(flashcardRepository.findByIdAndUserEmail(4L, EMAIL)).thenReturn(Optional.of(flashcard));
        when(reviewRepository.save(any())).thenAnswer(invocation -> {
            FlashcardReview saved = invocation.getArgument(0);
            org.springframework.test.util.ReflectionTestUtils.setField(saved, "id", 8L);
            return saved;
        });
        FlashcardReview stored = new FlashcardReview();
        stored.setFlashcard(flashcard);
        stored.setRating(FlashcardReviewRating.GOOD);
        org.springframework.test.util.ReflectionTestUtils.setField(stored, "id", 8L);
        when(reviewRepository.findByFlashcardIdAndUserEmailOrderByReviewedAtDesc(4L, EMAIL))
                .thenReturn(List.of(stored));

        var created = service.review(4L, review(FlashcardReviewRating.GOOD));
        var history = service.reviewHistory(4L);

        assertEquals(FlashcardReviewRating.GOOD, created.rating());
        assertEquals(1, history.size());
        assertEquals(FlashcardReviewRating.GOOD, history.getFirst().rating());
        verify(reviewRepository).save(any(FlashcardReview.class));
    }

    @Test
    void deletesReviewRowsBeforeDeletingFlashcard() {
        when(flashcardRepository.findByIdAndUserEmail(4L, EMAIL)).thenReturn(Optional.of(flashcard));

        service.delete(4L);

        InOrder order = inOrder(reviewRepository, flashcardRepository);
        order.verify(reviewRepository).deleteByFlashcardIdAndUserEmail(4L, EMAIL);
        order.verify(flashcardRepository).delete(flashcard);
    }

    @Test
    void listsCardsOnlyAfterVerifyingTopicOwnership() {
        when(topicRepository.findByIdAndUserEmail(2L, EMAIL)).thenReturn(Optional.of(topic));
        when(flashcardRepository.findByTopicIdAndUserEmailOrderByCreatedAtDesc(2L, EMAIL))
                .thenReturn(List.of(flashcard));
        assertEquals(1, service.listByTopic(2L).size());
        verify(flashcardRepository).findByTopicIdAndUserEmailOrderByCreatedAtDesc(2L, EMAIL);
    }

    private Flashcard card(Topic parent, long id) {
        Flashcard result = new Flashcard();
        result.setTopic(parent);
        result.setUser(parent.getUser());
        result.setFront("Front");
        result.setBack("Back");
        org.springframework.test.util.ReflectionTestUtils.setField(result, "id", id);
        return result;
    }

    private FlashcardRequest request(String front, String back) {
        FlashcardRequest request = new FlashcardRequest();
        request.setFront(front);
        request.setBack(back);
        return request;
    }

    private FlashcardReviewRequest review(FlashcardReviewRating rating) {
        FlashcardReviewRequest request = new FlashcardReviewRequest();
        request.setRating(rating);
        return request;
    }
}
