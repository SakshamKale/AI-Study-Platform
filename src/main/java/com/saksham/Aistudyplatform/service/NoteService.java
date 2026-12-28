package com.saksham.Aistudyplatform.service;

import java.util.List;

import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.saksham.Aistudyplatform.ai.NoteGenerator;
import com.saksham.Aistudyplatform.dto.GeneratedNotePayload;
import com.saksham.Aistudyplatform.dto.NoteRequest;
import com.saksham.Aistudyplatform.dto.NoteResponse;
import com.saksham.Aistudyplatform.entity.Note;
import com.saksham.Aistudyplatform.entity.NoteSource;
import com.saksham.Aistudyplatform.entity.Topic;
import com.saksham.Aistudyplatform.exception.NoteNotFoundException;
import com.saksham.Aistudyplatform.exception.TopicNotFoundException;
import com.saksham.Aistudyplatform.repository.NoteRepository;
import com.saksham.Aistudyplatform.repository.QuizRepository;
import com.saksham.Aistudyplatform.repository.TopicRepository;

import tools.jackson.core.JacksonException;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

@Service
public class NoteService {

    private final TopicRepository topicRepository;
    private final NoteRepository noteRepository;
    private final ObjectMapper objectMapper;
    private final NoteGenerator noteGenerator;
    private final QuizRepository quizRepository;

    public NoteService(
            TopicRepository topicRepository,
            NoteRepository noteRepository,
            ObjectMapper objectMapper,
            NoteGenerator noteGenerator,
            QuizRepository quizRepository) {
        this.topicRepository = topicRepository;
        this.noteRepository = noteRepository;
        this.objectMapper = objectMapper;
        this.noteGenerator = noteGenerator;
        this.quizRepository = quizRepository;
    }

    @Transactional
    public NoteResponse createNote(Long topicId, NoteRequest request) {
        String email = authenticatedEmail();
        Topic topic = findOwnedTopic(topicId, email);

        Note note = new Note();
        note.setTopic(topic);
        note.setUser(topic.getUser());
        note.setSource(NoteSource.MANUAL);
        applyRequest(note, request);

        return toResponse(noteRepository.save(note));
    }

    @Transactional
    public NoteResponse generateNote(Long topicId) {
        String email = authenticatedEmail();
        Topic topic = findOwnedTopic(topicId, email);
        GeneratedNotePayload payload = noteGenerator.generate(topic.getSubject(), topic.getTopic());

        Note note = new Note();
        note.setTopic(topic);
        note.setUser(topic.getUser());
        note.setSource(NoteSource.AI);
        applyGeneratedPayload(note, payload);

        return toResponse(noteRepository.save(note));
    }

    @Transactional
    public NoteResponse saveGeneratedNote(Long topicId, GeneratedNotePayload payload) {
        String email = authenticatedEmail();
        Topic topic = findOwnedTopic(topicId, email);
        Note note = new Note();
        note.setTopic(topic);
        note.setUser(topic.getUser());
        note.setSource(NoteSource.AI);
        applyGeneratedPayload(note, payload);
        return toResponse(noteRepository.save(note));
    }

    @Transactional(readOnly = true)
    public List<NoteResponse> getNotesByTopic(Long topicId) {
        String email = authenticatedEmail();
        findOwnedTopic(topicId, email);

        return noteRepository.findByTopicIdAndUserEmailOrderByUpdatedAtDesc(topicId, email)
                .stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public NoteResponse getNoteById(Long noteId) {
        return toResponse(findOwnedNote(noteId, authenticatedEmail()));
    }

    @Transactional
    public NoteResponse updateNote(Long noteId, NoteRequest request) {
        Note note = findOwnedNote(noteId, authenticatedEmail());
        applyRequest(note, request);
        return toResponse(noteRepository.save(note));
    }

    @Transactional
    public void deleteNote(Long noteId) {
        Note note = findOwnedNote(noteId, authenticatedEmail());
        quizRepository.clearSourceNoteReference(noteId);
        noteRepository.delete(note);
    }

    private String authenticatedEmail() {
        return SecurityContextHolder.getContext().getAuthentication().getName();
    }

    private Topic findOwnedTopic(Long topicId, String email) {
        return topicRepository.findByIdAndUserEmail(topicId, email)
                .orElseThrow(() -> new TopicNotFoundException(topicId));
    }

    private Note findOwnedNote(Long noteId, String email) {
        return noteRepository.findByIdAndUserEmail(noteId, email)
                .orElseThrow(() -> new NoteNotFoundException(noteId));
    }

    private void applyRequest(Note note, NoteRequest request) {
        note.setTitle(request.getTitle());
        note.setSummary(request.getSummary());
        note.setKeyConceptsJson(writeList(request.getKeyConcepts()));
        note.setExamplesJson(writeList(request.getExamples()));
        note.setPracticeQuestionsJson(writeList(request.getPracticeQuestions()));
        note.setDiagram(normalizeDiagram(request.getDiagram()));
    }

    private void applyGeneratedPayload(Note note, GeneratedNotePayload payload) {
        note.setTitle(payload.getTitle());
        note.setSummary(payload.getSummary());
        note.setKeyConceptsJson(writeList(payload.getKeyConcepts()));
        note.setExamplesJson(writeList(payload.getExamples()));
        note.setPracticeQuestionsJson(writeList(payload.getPracticeQuestions()));
        note.setDiagram(normalizeDiagram(payload.getDiagram()));
    }

    private String writeList(List<String> values) {
        try {
            return objectMapper.writeValueAsString(values);
        } catch (JacksonException exception) {
            throw new IllegalStateException("Could not serialize note list data", exception);
        }
    }

    private List<String> readList(String json) {
        try {
            return objectMapper.readValue(json, new TypeReference<List<String>>() { });
        } catch (JacksonException exception) {
            throw new IllegalStateException("Could not read stored note list data", exception);
        }
    }

    private String normalizeDiagram(String diagram) {
        return diagram == null || diagram.isBlank() ? null : diagram;
    }

    private NoteResponse toResponse(Note note) {
        return new NoteResponse(
                note.getId(),
                note.getTopic().getId(),
                note.getTitle(),
                note.getSummary(),
                readList(note.getKeyConceptsJson()),
                readList(note.getExamplesJson()),
                readList(note.getPracticeQuestionsJson()),
                note.getDiagram(),
                note.getSource(),
                note.getCreatedAt(),
                note.getUpdatedAt());
    }
}
