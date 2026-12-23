package com.saksham.Aistudyplatform.service;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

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

import com.saksham.Aistudyplatform.ai.QuizGenerator;
import com.saksham.Aistudyplatform.dto.GeneratedQuizPayload;
import com.saksham.Aistudyplatform.entity.Note;
import com.saksham.Aistudyplatform.entity.Topic;
import com.saksham.Aistudyplatform.exception.AiGenerationException;
import com.saksham.Aistudyplatform.exception.TopicNotFoundException;
import com.saksham.Aistudyplatform.repository.NoteRepository;
import com.saksham.Aistudyplatform.repository.TopicRepository;

@ExtendWith(MockitoExtension.class)
class QuizGenerationServiceTest {
    private static final String EMAIL = "learner@example.com";

    @Mock private TopicRepository topicRepository;
    @Mock private NoteRepository noteRepository;
    @Mock private QuizGenerator quizGenerator;
    @Mock private QuizService quizService;
    private QuizGenerationService service;

    @BeforeEach void setUp() {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(EMAIL, null, List.of()));
        service = new QuizGenerationService(topicRepository, noteRepository, quizGenerator, quizService);
    }

    @AfterEach void clear() { SecurityContextHolder.clearContext(); }

    @Test void usesNewestOwnedNoteAsContextAndPersistsAfterGeneration() {
        Topic topic = new Topic();
        topic.setSubject("Java");
        topic.setTopic("Collections");
        Note note = new Note();
        note.setTitle("Collection types");
        note.setSummary("Lists preserve order");
        note.setKeyConceptsJson("[\"List\"]");
        note.setExamplesJson("[\"ArrayList\"]");
        note.setPracticeQuestionsJson("[\"Compare list and set\"]");
        ReflectionTestUtils.setField(note, "id", 44L);
        when(topicRepository.findByIdAndUserEmail(7L, EMAIL)).thenReturn(Optional.of(topic));
        when(noteRepository.findFirstByTopicIdAndUserEmailOrderByUpdatedAtDesc(7L, EMAIL)).thenReturn(Optional.of(note));
        GeneratedQuizPayload payload = new GeneratedQuizPayload();
        when(quizGenerator.generate(eq("Java"), eq("Collections"), any())).thenReturn(payload);

        service.generate(7L);

        verify(quizGenerator).generate(eq("Java"), eq("Collections"), argThat(context ->
                context.contains("Lists preserve order") && context.contains("ArrayList")));
        verify(quizService).saveGeneratedQuiz(7L, EMAIL, 44L, payload);
    }

    @Test void noSavedNotesUsesTopicOnlyContext() {
        Topic topic = new Topic();
        topic.setSubject("Java");
        topic.setTopic("Collections");
        when(topicRepository.findByIdAndUserEmail(7L, EMAIL)).thenReturn(Optional.of(topic));
        when(noteRepository.findFirstByTopicIdAndUserEmailOrderByUpdatedAtDesc(7L, EMAIL)).thenReturn(Optional.empty());
        when(quizGenerator.generate("Java", "Collections", "")).thenReturn(new GeneratedQuizPayload());

        service.generate(7L);

        verify(quizService).saveGeneratedQuiz(eq(7L), eq(EMAIL), org.mockito.ArgumentMatchers.isNull(), any());
    }

    @Test void missingOrNonOwnedTopicNeverCallsAiOrPersists() {
        when(topicRepository.findByIdAndUserEmail(99L, EMAIL)).thenReturn(Optional.empty());

        assertThrows(TopicNotFoundException.class, () -> service.generate(99L));

        verifyNoInteractions(noteRepository, quizGenerator, quizService);
    }

    @Test void aiFailureDoesNotStartQuizPersistence() {
        Topic topic = new Topic();
        topic.setSubject("Java");
        topic.setTopic("Collections");
        when(topicRepository.findByIdAndUserEmail(7L, EMAIL)).thenReturn(Optional.of(topic));
        when(noteRepository.findFirstByTopicIdAndUserEmailOrderByUpdatedAtDesc(7L, EMAIL)).thenReturn(Optional.empty());
        when(quizGenerator.generate("Java", "Collections", "")).thenThrow(new AiGenerationException("failed"));

        assertThrows(AiGenerationException.class, () -> service.generate(7L));

        verifyNoInteractions(quizService);
    }
}
