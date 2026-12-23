package com.saksham.Aistudyplatform.service;

import java.util.Optional;

import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;

import com.saksham.Aistudyplatform.ai.QuizGenerator;
import com.saksham.Aistudyplatform.dto.GeneratedQuizPayload;
import com.saksham.Aistudyplatform.dto.QuizResponse;
import com.saksham.Aistudyplatform.entity.Note;
import com.saksham.Aistudyplatform.entity.Topic;
import com.saksham.Aistudyplatform.exception.TopicNotFoundException;
import com.saksham.Aistudyplatform.repository.NoteRepository;
import com.saksham.Aistudyplatform.repository.TopicRepository;

/** Coordinates short database reads, the external Gemini call, and a short save transaction. */
@Service
public class QuizGenerationService {
    private final TopicRepository topicRepository;
    private final NoteRepository noteRepository;
    private final QuizGenerator quizGenerator;
    private final QuizService quizService;

    public QuizGenerationService(TopicRepository topicRepository, NoteRepository noteRepository,
            QuizGenerator quizGenerator, QuizService quizService) {
        this.topicRepository = topicRepository;
        this.noteRepository = noteRepository;
        this.quizGenerator = quizGenerator;
        this.quizService = quizService;
    }

    public QuizResponse generate(Long topicId) {
        String email = SecurityContextHolder.getContext().getAuthentication().getName();
        Topic topic = topicRepository.findByIdAndUserEmail(topicId, email)
                .orElseThrow(() -> new TopicNotFoundException(topicId));
        Optional<Note> sourceNote = noteRepository
                .findFirstByTopicIdAndUserEmailOrderByUpdatedAtDesc(topicId, email);

        String studyContext = sourceNote.map(this::studyContext).orElse("");
        GeneratedQuizPayload payload = quizGenerator.generate(topic.getSubject(), topic.getTopic(), studyContext);
        return quizService.saveGeneratedQuiz(topicId, email, sourceNote.map(Note::getId).orElse(null), payload);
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
