package com.saksham.Aistudyplatform.service;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.util.ReflectionTestUtils;

import com.saksham.Aistudyplatform.ai.FlashcardGenerator;
import com.saksham.Aistudyplatform.dto.GeneratedFlashcardsPayload;
import com.saksham.Aistudyplatform.dto.FlashcardRequest;
import com.saksham.Aistudyplatform.entity.Note;
import com.saksham.Aistudyplatform.entity.Topic;
import com.saksham.Aistudyplatform.exception.AiGenerationException;
import com.saksham.Aistudyplatform.exception.TopicNotFoundException;
import com.saksham.Aistudyplatform.repository.NoteRepository;
import com.saksham.Aistudyplatform.repository.TopicRepository;

@ExtendWith(MockitoExtension.class)
class FlashcardGenerationServiceTest {
    private static final String EMAIL = "learner@example.com";

    @Mock private TopicRepository topicRepository;
    @Mock private NoteRepository noteRepository;
    @Mock private FlashcardGenerator flashcardGenerator;
    @Mock private FlashcardService flashcardService;
    private FlashcardGenerationService service;

    @BeforeEach
    void setUp() {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(EMAIL, null, List.of()));
        service = new FlashcardGenerationService(topicRepository, noteRepository, flashcardGenerator, flashcardService);
    }

    @AfterEach
    void clear() { SecurityContextHolder.clearContext(); }

    @Test
    void sendsNewestOwnedNoteAsContextAndSavesGeneratedCards() {
        Topic topic = topic();
        Note note = new Note();
        note.setTitle("Collection types");
        note.setSummary("Lists preserve order");
        note.setKeyConceptsJson("[\"List\"]");
        note.setExamplesJson("[\"ArrayList\"]");
        note.setPracticeQuestionsJson("[\"Compare list and set\"]");
        ReflectionTestUtils.setField(note, "id", 44L);
        GeneratedFlashcardsPayload payload = payload();
        when(topicRepository.findByIdAndUserEmail(7L, EMAIL)).thenReturn(Optional.of(topic));
        when(noteRepository.findFirstByTopicIdAndUserEmailOrderByUpdatedAtDesc(7L, EMAIL))
                .thenReturn(Optional.of(note));
        when(flashcardGenerator.generate(eq("Java"), eq("Collections"), any())).thenReturn(payload);

        service.generate(7L);

        verify(flashcardGenerator).generate(eq("Java"), eq("Collections"), org.mockito.ArgumentMatchers.argThat(
                context -> context.contains("Lists preserve order") && context.contains("ArrayList")));
        verify(flashcardService).saveGeneratedFlashcards(7L, EMAIL, payload);
    }

    @Test
    void fallsBackToSubjectAndTopicWhenNoNoteExists() {
        Topic topic = topic();
        when(topicRepository.findByIdAndUserEmail(7L, EMAIL)).thenReturn(Optional.of(topic));
        when(noteRepository.findFirstByTopicIdAndUserEmailOrderByUpdatedAtDesc(7L, EMAIL))
                .thenReturn(Optional.empty());
        when(flashcardGenerator.generate("Java", "Collections", "")).thenReturn(payload());

        service.generate(7L);

        verify(flashcardService).saveGeneratedFlashcards(eq(7L), eq(EMAIL), any());
    }

    @Test
    void missingOrNonOwnedTopicDoesNotCallAiOrSave() {
        when(topicRepository.findByIdAndUserEmail(99L, EMAIL)).thenReturn(Optional.empty());

        assertThrows(TopicNotFoundException.class, () -> service.generate(99L));

        verifyNoInteractions(noteRepository, flashcardGenerator, flashcardService);
    }

    @Test
    void aiFailureDoesNotSaveAnyCards() {
        when(topicRepository.findByIdAndUserEmail(7L, EMAIL)).thenReturn(Optional.of(topic()));
        when(noteRepository.findFirstByTopicIdAndUserEmailOrderByUpdatedAtDesc(7L, EMAIL))
                .thenReturn(Optional.empty());
        when(flashcardGenerator.generate("Java", "Collections", ""))
                .thenThrow(new AiGenerationException("failed"));

        assertThrows(AiGenerationException.class, () -> service.generate(7L));

        verifyNoInteractions(flashcardService);
    }

    private Topic topic() {
        Topic topic = new Topic();
        topic.setSubject("Java");
        topic.setTopic("Collections");
        return topic;
    }

    private GeneratedFlashcardsPayload payload() {
        GeneratedFlashcardsPayload payload = new GeneratedFlashcardsPayload();
        payload.setFlashcards(java.util.stream.IntStream.range(0, 5).mapToObj(i -> {
            FlashcardRequest card = new FlashcardRequest();
            card.setFront("Question " + i + "?");
            card.setBack("Answer " + i);
            return card;
        }).toList());
        return payload;
    }
}
