package com.saksham.Aistudyplatform.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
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
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import com.saksham.Aistudyplatform.dto.NoteRequest;
import com.saksham.Aistudyplatform.dto.GeneratedNotePayload;
import com.saksham.Aistudyplatform.ai.NoteGenerator;
import com.saksham.Aistudyplatform.entity.AppUser;
import com.saksham.Aistudyplatform.entity.Note;
import com.saksham.Aistudyplatform.entity.NoteSource;
import com.saksham.Aistudyplatform.entity.Topic;
import com.saksham.Aistudyplatform.exception.NoteNotFoundException;
import com.saksham.Aistudyplatform.exception.TopicNotFoundException;
import com.saksham.Aistudyplatform.exception.AiGenerationException;
import com.saksham.Aistudyplatform.repository.NoteRepository;
import com.saksham.Aistudyplatform.repository.TopicRepository;
import com.saksham.Aistudyplatform.repository.QuizRepository;

import tools.jackson.databind.json.JsonMapper;

@ExtendWith(MockitoExtension.class)
class NoteServiceTest {

    private static final String USER_EMAIL = "student@example.com";

    @Mock
    private TopicRepository topicRepository;

    @Mock
    private NoteRepository noteRepository;

    @Mock
    private NoteGenerator noteGenerator;

    @Mock
    private QuizRepository quizRepository;

    private NoteService noteService;
    private AppUser user;
    private Topic topic;

    @BeforeEach
    void setUp() {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(USER_EMAIL, null, List.of())
        );
        noteService = new NoteService(topicRepository, noteRepository, new JsonMapper(), noteGenerator, quizRepository);
        user = new AppUser("Student", USER_EMAIL, "encoded-password");
        topic = new Topic();
        topic.setUser(user);
        topic.setSubject("Java");
        topic.setTopic("Collections");
    }

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void createNoteSavesManualNoteForOwnedTopic() {
        when(topicRepository.findByIdAndUserEmail(1L, USER_EMAIL))
                .thenReturn(Optional.of(topic));
        when(noteRepository.save(any(Note.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        var response = noteService.createNote(1L, request("Lists"));

        assertEquals("Lists", response.getTitle());
        assertEquals(NoteSource.MANUAL, response.getSource());
        assertEquals(List.of("Concept"), response.getKeyConcepts());
        ArgumentCaptor<Note> noteCaptor = ArgumentCaptor.forClass(Note.class);
        verify(noteRepository).save(noteCaptor.capture());
        assertEquals(user, noteCaptor.getValue().getUser());
        assertEquals(topic, noteCaptor.getValue().getTopic());
    }

    @Test
    void deletingNoteClearsQuizSourceLinkBeforeDeletingNote() {
        Note note = new Note();
        note.setTopic(topic);
        when(noteRepository.findByIdAndUserEmail(7L, USER_EMAIL)).thenReturn(Optional.of(note));

        noteService.deleteNote(7L);

        org.mockito.InOrder order = org.mockito.Mockito.inOrder(quizRepository, noteRepository);
        order.verify(quizRepository).clearSourceNoteReference(7L);
        order.verify(noteRepository).delete(note);
    }

    @Test
    void createAndListRejectMissingOrNonOwnedTopic() {
        when(topicRepository.findByIdAndUserEmail(99L, USER_EMAIL))
                .thenReturn(Optional.empty());

        assertThrows(TopicNotFoundException.class,
                () -> noteService.createNote(99L, request("Lists")));
        assertThrows(TopicNotFoundException.class,
                () -> noteService.getNotesByTopic(99L));
        verify(noteRepository, never()).save(any(Note.class));
        verify(noteRepository, never())
                .findByTopicIdAndUserEmailOrderByUpdatedAtDesc(99L, USER_EMAIL);
    }

    @Test
    void generateNoteSavesAiNoteForOwnedTopic() {
        when(topicRepository.findByIdAndUserEmail(1L, USER_EMAIL))
                .thenReturn(Optional.of(topic));
        when(noteGenerator.generate("Java", "Collections"))
                .thenReturn(generatedPayload());
        when(noteRepository.save(any(Note.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        var response = noteService.generateNote(1L);

        assertEquals("Generated Collections", response.getTitle());
        assertEquals(NoteSource.AI, response.getSource());
        ArgumentCaptor<Note> noteCaptor = ArgumentCaptor.forClass(Note.class);
        verify(noteRepository).save(noteCaptor.capture());
        assertEquals(NoteSource.AI, noteCaptor.getValue().getSource());
        assertEquals(topic, noteCaptor.getValue().getTopic());
        assertEquals(user, noteCaptor.getValue().getUser());
    }

    @Test
    void generateNoteRejectsMissingOrNonOwnedTopicBeforeCallingAi() {
        when(topicRepository.findByIdAndUserEmail(99L, USER_EMAIL))
                .thenReturn(Optional.empty());

        assertThrows(TopicNotFoundException.class,
                () -> noteService.generateNote(99L));

        verifyNoInteractions(noteGenerator);
        verify(noteRepository, never()).save(any(Note.class));
    }

    @Test
    void generateNotePropagatesAiFailureWithoutSaving() {
        when(topicRepository.findByIdAndUserEmail(1L, USER_EMAIL))
                .thenReturn(Optional.of(topic));
        when(noteGenerator.generate("Java", "Collections"))
                .thenThrow(new AiGenerationException("upstream failure"));

        assertThrows(AiGenerationException.class,
                () -> noteService.generateNote(1L));

        verify(noteRepository, never()).save(any(Note.class));
    }

    @Test
    void getNotesByTopicReturnsOwnedNotesInRepositoryOrder() {
        Note newer = note("Newer", NoteSource.MANUAL);
        Note older = note("Older", NoteSource.AI);
        when(topicRepository.findByIdAndUserEmail(1L, USER_EMAIL))
                .thenReturn(Optional.of(topic));
        when(noteRepository.findByTopicIdAndUserEmailOrderByUpdatedAtDesc(1L, USER_EMAIL))
                .thenReturn(List.of(newer, older));

        var response = noteService.getNotesByTopic(1L);

        assertEquals(List.of("Newer", "Older"),
                response.stream().map(item -> item.getTitle()).toList());
    }

    @Test
    void getNoteRejectsMissingOrNonOwnedNote() {
        when(noteRepository.findByIdAndUserEmail(99L, USER_EMAIL))
                .thenReturn(Optional.empty());

        assertThrows(NoteNotFoundException.class,
                () -> noteService.getNoteById(99L));
    }

    @Test
    void getNoteReturnsOwnedNote() {
        Note note = note("Lists", NoteSource.MANUAL);
        when(noteRepository.findByIdAndUserEmail(1L, USER_EMAIL))
                .thenReturn(Optional.of(note));

        var response = noteService.getNoteById(1L);

        assertEquals("Lists", response.getTitle());
        assertEquals(NoteSource.MANUAL, response.getSource());
    }

    @Test
    void updateNotePreservesOriginalSource() {
        Note note = note("Old title", NoteSource.AI);
        when(noteRepository.findByIdAndUserEmail(1L, USER_EMAIL))
                .thenReturn(Optional.of(note));
        when(noteRepository.save(any(Note.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        var response = noteService.updateNote(1L, request("Updated title"));

        assertEquals("Updated title", response.getTitle());
        assertEquals(NoteSource.AI, response.getSource());
    }

    @Test
    void updateAndDeleteRejectMissingOrNonOwnedNote() {
        when(noteRepository.findByIdAndUserEmail(99L, USER_EMAIL))
                .thenReturn(Optional.empty());

        assertThrows(NoteNotFoundException.class,
                () -> noteService.updateNote(99L, request("Lists")));
        assertThrows(NoteNotFoundException.class,
                () -> noteService.deleteNote(99L));
        verify(noteRepository, never()).save(any(Note.class));
        verify(noteRepository, never()).delete(any(Note.class));
    }

    @Test
    void deleteNoteDeletesOwnedNote() {
        Note note = note("Lists", NoteSource.MANUAL);
        when(noteRepository.findByIdAndUserEmail(1L, USER_EMAIL))
                .thenReturn(Optional.of(note));

        noteService.deleteNote(1L);

        verify(noteRepository).delete(note);
    }

    private NoteRequest request(String title) {
        NoteRequest request = new NoteRequest();
        request.setTitle(title);
        request.setSummary("A concise summary");
        request.setKeyConcepts(List.of("Concept"));
        request.setExamples(List.of("Example"));
        request.setPracticeQuestions(List.of("Question"));
        request.setDiagram(" ");
        return request;
    }

    private Note note(String title, NoteSource source) {
        Note note = new Note();
        note.setTopic(topic);
        note.setUser(user);
        note.setTitle(title);
        note.setSummary("A concise summary");
        note.setKeyConceptsJson("[\"Concept\"]");
        note.setExamplesJson("[\"Example\"]");
        note.setPracticeQuestionsJson("[\"Question\"]");
        note.setSource(source);
        return note;
    }

    private GeneratedNotePayload generatedPayload() {
        GeneratedNotePayload payload = new GeneratedNotePayload();
        payload.setTitle("Generated Collections");
        payload.setSummary("Generated summary");
        payload.setKeyConcepts(List.of("Concept"));
        payload.setExamples(List.of("Example"));
        payload.setPracticeQuestions(List.of("Question"));
        return payload;
    }
}
