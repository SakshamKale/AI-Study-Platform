package com.saksham.Aistudyplatform.service;

import java.util.List;
import java.util.Optional;

import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;

import com.saksham.Aistudyplatform.ai.FlashcardGenerator;
import com.saksham.Aistudyplatform.dto.FlashcardResponse;
import com.saksham.Aistudyplatform.dto.GeneratedFlashcardsPayload;
import com.saksham.Aistudyplatform.entity.Note;
import com.saksham.Aistudyplatform.entity.Topic;
import com.saksham.Aistudyplatform.exception.TopicNotFoundException;
import com.saksham.Aistudyplatform.repository.NoteRepository;
import com.saksham.Aistudyplatform.repository.TopicRepository;

/** Checks ownership and gathers context before Gemini, then delegates a short save transaction. */
@Service
public class FlashcardGenerationService {
    private final TopicRepository topicRepository;
    private final NoteRepository noteRepository;
    private final FlashcardGenerator flashcardGenerator;
    private final FlashcardService flashcardService;

    public FlashcardGenerationService(TopicRepository topicRepository, NoteRepository noteRepository,
            FlashcardGenerator flashcardGenerator, FlashcardService flashcardService) {
        this.topicRepository = topicRepository;
        this.noteRepository = noteRepository;
        this.flashcardGenerator = flashcardGenerator;
        this.flashcardService = flashcardService;
    }

    public List<FlashcardResponse> generate(Long topicId) {
        String email = SecurityContextHolder.getContext().getAuthentication().getName();
        Topic topic = topicRepository.findByIdAndUserEmail(topicId, email)
                .orElseThrow(() -> new TopicNotFoundException(topicId));
        Optional<Note> latestNote = noteRepository
                .findFirstByTopicIdAndUserEmailOrderByUpdatedAtDesc(topicId, email);
        String studyContext = latestNote.map(this::studyContext).orElse("");

        GeneratedFlashcardsPayload payload = flashcardGenerator.generate(
                topic.getSubject(), topic.getTopic(), studyContext);
        return flashcardService.saveGeneratedFlashcards(topicId, email, payload);
    }

    private String studyContext(Note note) {
        return "Note title: " + note.getTitle()
                + "\nSummary: " + note.getSummary()
                + "\nKey concepts (JSON): " + note.getKeyConceptsJson()
                + "\nExamples (JSON): " + note.getExamplesJson()
                + "\nPractice questions (JSON): " + note.getPracticeQuestionsJson()
                + (note.getDiagram() == null ? "" : "\nDiagram: " + note.getDiagram());
    }
}
