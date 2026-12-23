package com.saksham.Aistudyplatform.service;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.saksham.Aistudyplatform.dto.*;
import com.saksham.Aistudyplatform.entity.*;
import com.saksham.Aistudyplatform.exception.InvalidQuizAttemptException;
import com.saksham.Aistudyplatform.exception.QuizLockedException;
import com.saksham.Aistudyplatform.exception.QuizNotFoundException;
import com.saksham.Aistudyplatform.exception.TopicNotFoundException;
import com.saksham.Aistudyplatform.repository.*;
import tools.jackson.core.JacksonException;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

@Service
public class QuizService {
    private final TopicRepository topicRepository;
    private final QuizRepository quizRepository;
    private final QuizQuestionRepository questionRepository;
    private final QuizAttemptRepository attemptRepository;
    private final QuizAttemptAnswerRepository answerRepository;
    private final ObjectMapper objectMapper;
    private final NoteRepository noteRepository;

    public QuizService(TopicRepository topicRepository, QuizRepository quizRepository,
            QuizQuestionRepository questionRepository, QuizAttemptRepository attemptRepository,
            QuizAttemptAnswerRepository answerRepository, ObjectMapper objectMapper, NoteRepository noteRepository) {
        this.topicRepository = topicRepository;
        this.quizRepository = quizRepository;
        this.questionRepository = questionRepository;
        this.attemptRepository = attemptRepository;
        this.answerRepository = answerRepository;
        this.objectMapper = objectMapper;
        this.noteRepository = noteRepository;
    }

    @Transactional
    public QuizResponse saveGeneratedQuiz(Long topicId, String ownerEmail, Long sourceNoteId,
            GeneratedQuizPayload payload) {
        Topic topic = topicRepository.findByIdAndUserEmail(topicId, ownerEmail)
                .orElseThrow(() -> new TopicNotFoundException(topicId));
        Note sourceNote = sourceNoteId == null ? null : noteRepository.findByIdAndUserEmail(sourceNoteId, ownerEmail)
                .filter(note -> note.getTopic().getId().equals(topicId))
                .orElseThrow(() -> new com.saksham.Aistudyplatform.exception.NoteNotFoundException(sourceNoteId));
        Quiz quiz = new Quiz();
        quiz.setTopic(topic);
        quiz.setUser(topic.getUser());
        quiz.setTitle(payload.getTitle().trim());
        quiz.setSource(QuizSource.AI);
        quiz.setSourceNote(sourceNote);
        quiz = quizRepository.save(quiz);
        saveQuestions(quiz, payload.getQuestions());
        return quizResponse(quiz, questionRepository.findByQuizIdOrderByPosition(quiz.getId()));
    }

    @Transactional
    public QuizResponse createQuiz(Long topicId, QuizRequest request) {
        Topic topic = ownedTopic(topicId);
        Quiz quiz = new Quiz();
        quiz.setTopic(topic);
        quiz.setUser(topic.getUser());
        quiz.setTitle(request.getTitle().trim());
        quiz.setSource(QuizSource.MANUAL);
        quiz = quizRepository.save(quiz);
        saveQuestions(quiz, request.getQuestions());
        return quizResponse(quiz, questionRepository.findByQuizIdOrderByPosition(quiz.getId()));
    }

    @Transactional(readOnly = true)
    public List<QuizResponse> listQuizzes(Long topicId) {
        ownedTopic(topicId);
        return quizRepository.findByTopicIdAndUserEmailOrderByCreatedAtDesc(topicId, email())
                .stream().map(this::summaryResponse).toList();
    }

    @Transactional(readOnly = true)
    public QuizResponse getQuiz(Long quizId) {
        Quiz quiz = ownedQuiz(quizId);
        return quizResponse(quiz, questionRepository.findByQuizIdOrderByPosition(quizId));
    }

    @Transactional
    public QuizResponse updateQuiz(Long quizId, QuizRequest request) {
        Quiz quiz = ownedQuiz(quizId);
        if (attemptRepository.countByQuizIdAndUserEmail(quizId, email()) > 0) {
            throw new QuizLockedException();
        }
        quiz.setTitle(request.getTitle().trim());
        answerRepository.deleteByAttemptQuizId(quizId);
        attemptRepository.deleteByQuizIdAndUserEmail(quizId, email());
        questionRepository.deleteByQuizId(quizId);
        quizRepository.save(quiz);
        saveQuestions(quiz, request.getQuestions());
        return quizResponse(quiz, questionRepository.findByQuizIdOrderByPosition(quizId));
    }

    @Transactional
    public void deleteQuiz(Long quizId) {
        ownedQuiz(quizId);
        deleteQuizChildren(quizId, email());
    }

    @Transactional
    public QuizAttemptResponse submitAttempt(Long quizId, QuizAttemptRequest request) {
        Quiz quiz = ownedQuiz(quizId);
        List<QuizQuestion> questions = questionRepository.findByQuizIdOrderByPosition(quizId);
        Map<Long, QuizQuestion> byId = new HashMap<>();
        questions.forEach(question -> byId.put(question.getId(), question));
        if (request.getAnswers().size() != questions.size()) {
            throw new InvalidQuizAttemptException("Answer every quiz question exactly once");
        }
        Set<Long> submittedIds = new HashSet<>();
        for (QuizAnswerRequest answer : request.getAnswers()) {
            if (!submittedIds.add(answer.getQuestionId()) || !byId.containsKey(answer.getQuestionId())) {
                throw new InvalidQuizAttemptException("Answers must contain each quiz question exactly once");
            }
        }

        QuizAttempt attempt = new QuizAttempt();
        attempt.setQuiz(quiz);
        attempt.setUser(quiz.getUser());
        attempt.setQuestionCount(questions.size());
        int correct = 0;
        for (QuizAnswerRequest submitted : request.getAnswers()) {
            QuizQuestion question = byId.get(submitted.getQuestionId());
            if (submitted.getSelectedOptionIndex() < 0 || submitted.getSelectedOptionIndex() > 3) {
                throw new InvalidQuizAttemptException("Selected option must be between 0 and 3");
            }
            if (submitted.getSelectedOptionIndex() == question.getCorrectOptionIndex()) correct++;
        }
        attempt.setCorrectCount(correct);
        attempt = attemptRepository.save(attempt);

        List<QuizAttemptAnswer> savedAnswers = new ArrayList<>();
        List<QuizAttemptResponse.AnswerResult> results = new ArrayList<>();
        for (QuizAnswerRequest submitted : request.getAnswers()) {
            QuizQuestion question = byId.get(submitted.getQuestionId());
            boolean isCorrect = submitted.getSelectedOptionIndex() == question.getCorrectOptionIndex();
            QuizAttemptAnswer answer = new QuizAttemptAnswer();
            answer.setAttempt(attempt);
            answer.setQuestion(question);
            answer.setSelectedOptionIndex(submitted.getSelectedOptionIndex());
            answer.setCorrect(isCorrect);
            savedAnswers.add(answer);
            results.add(new QuizAttemptResponse.AnswerResult(question.getId(),
                    submitted.getSelectedOptionIndex(), question.getCorrectOptionIndex(),
                    isCorrect, question.getExplanation()));
        }
        answerRepository.saveAll(savedAnswers);
        return new QuizAttemptResponse(attempt.getId(), quizId, correct, questions.size(),
                attempt.getSubmittedAt(), results);
    }

    @Transactional(readOnly = true)
    public List<QuizAttemptSummary> listAttempts(Long quizId) {
        ownedQuiz(quizId);
        return attemptRepository.findByQuizIdAndUserEmailOrderBySubmittedAtDesc(quizId, email())
                .stream().map(a -> new QuizAttemptSummary(a.getId(), a.getCorrectCount(),
                        a.getQuestionCount(), a.getSubmittedAt())).toList();
    }

    void deleteQuizChildren(Long quizId, String ownerEmail) {
        answerRepository.deleteByAttemptQuizId(quizId);
        attemptRepository.deleteByQuizIdAndUserEmail(quizId, ownerEmail);
        questionRepository.deleteByQuizId(quizId);
        quizRepository.deleteByIdAndUserEmail(quizId, ownerEmail);
    }

    @Transactional(readOnly = true)
    List<Quiz> quizzesForTopicCleanup(Long topicId, String ownerEmail) {
        return quizRepository.findByTopicIdAndUserEmail(topicId, ownerEmail);
    }

    private void saveQuestions(Quiz quiz, List<QuizQuestionRequest> requests) {
        List<QuizQuestion> questions = new ArrayList<>();
        for (int i = 0; i < requests.size(); i++) {
            QuizQuestionRequest request = requests.get(i);
            QuizQuestion question = new QuizQuestion();
            question.setQuiz(quiz);
            question.setPosition(i);
            question.setPrompt(request.getPrompt().trim());
            question.setOptionsJson(writeOptions(request.getOptions()));
            question.setCorrectOptionIndex(request.getCorrectOptionIndex());
            question.setExplanation(request.getExplanation());
            questions.add(question);
        }
        questionRepository.saveAll(questions);
    }

    private QuizResponse summaryResponse(Quiz quiz) {
        var latest = attemptRepository.findFirstByQuizIdAndUserEmailOrderBySubmittedAtDesc(quiz.getId(), email());
        return new QuizResponse(quiz.getId(), quiz.getTopic().getId(), quiz.getTitle(), quiz.getSource(),
                quiz.getSourceNote() == null ? null : quiz.getSourceNote().getId(),
                List.of(), attemptRepository.countByQuizIdAndUserEmail(quiz.getId(), email()),
                latest.map(QuizAttempt::getCorrectCount).orElse(null),
                latest.map(QuizAttempt::getQuestionCount).orElse(null),
                latest.map(QuizAttempt::getSubmittedAt).orElse(null));
    }

    private QuizResponse quizResponse(Quiz quiz, List<QuizQuestion> questions) {
        List<QuizQuestionResponse> publicQuestions = questions.stream().map(q ->
                new QuizQuestionResponse(q.getId(), q.getPosition(), q.getPrompt(), readOptions(q.getOptionsJson()))).toList();
        return new QuizResponse(quiz.getId(), quiz.getTopic().getId(), quiz.getTitle(), quiz.getSource(),
                quiz.getSourceNote() == null ? null : quiz.getSourceNote().getId(),
                publicQuestions, attemptRepository.countByQuizIdAndUserEmail(quiz.getId(), email()),
                null, null, null);
    }

    private Topic ownedTopic(Long id) {
        return topicRepository.findByIdAndUserEmail(id, email()).orElseThrow(() -> new TopicNotFoundException(id));
    }
    private Quiz ownedQuiz(Long id) {
        return quizRepository.findByIdAndUserEmail(id, email()).orElseThrow(() -> new QuizNotFoundException(id));
    }
    private String email() { return SecurityContextHolder.getContext().getAuthentication().getName(); }

    private String writeOptions(List<String> options) {
        try { return objectMapper.writeValueAsString(options); }
        catch (JacksonException exception) { throw new IllegalStateException("Could not store quiz options", exception); }
    }

    private List<String> readOptions(String json) {
        try { return objectMapper.readValue(json, new TypeReference<List<String>>() { }); }
        catch (JacksonException exception) { throw new IllegalStateException("Could not read quiz options", exception); }
    }
}
