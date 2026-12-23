package com.saksham.Aistudyplatform.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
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
import org.springframework.test.util.ReflectionTestUtils;
import com.saksham.Aistudyplatform.dto.*;
import com.saksham.Aistudyplatform.entity.*;
import com.saksham.Aistudyplatform.exception.*;
import com.saksham.Aistudyplatform.repository.*;
import tools.jackson.databind.json.JsonMapper;

@ExtendWith(MockitoExtension.class)
class QuizServiceTest {
    private static final String EMAIL = "quiz@example.com";
    @Mock private TopicRepository topicRepository;
    @Mock private QuizRepository quizRepository;
    @Mock private QuizQuestionRepository questionRepository;
    @Mock private QuizAttemptRepository attemptRepository;
    @Mock private QuizAttemptAnswerRepository answerRepository;
    private QuizService service;
    private Topic topic;
    private Quiz quiz;

    @BeforeEach void setUp() {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(EMAIL, null, List.of()));
        service = new QuizService(topicRepository, quizRepository, questionRepository,
                attemptRepository, answerRepository, new JsonMapper(), mock(NoteRepository.class));
        topic = new Topic();
        topic.setUser(new AppUser("Student", EMAIL, "hash"));
        topic.setTopic("Collections");
        topic.setSubject("Java");
        quiz = new Quiz();
        quiz.setTopic(topic);
        quiz.setUser(topic.getUser());
        quiz.setTitle("Collections quiz");
        quiz.setSource(QuizSource.MANUAL);
        ReflectionTestUtils.setField(quiz, "id", 5L);
    }
    @AfterEach void clear() { SecurityContextHolder.clearContext(); }

    @Test void createsManualQuizAndStoresQuestionOptions() {
        when(topicRepository.findByIdAndUserEmail(1L, EMAIL)).thenReturn(Optional.of(topic));
        when(quizRepository.save(any())).thenAnswer(inv -> { Quiz q = inv.getArgument(0); ReflectionTestUtils.setField(q, "id", 5L); return q; });
        when(questionRepository.findByQuizIdOrderByPosition(5L)).thenReturn(List.of());
        service.createQuiz(1L, request());
        ArgumentCaptor<QuizQuestion> captor = ArgumentCaptor.forClass(QuizQuestion.class);
        verify(questionRepository).saveAll(any());
        verify(quizRepository).save(argThat(q -> q.getSource() == QuizSource.MANUAL && q.getUser() == topic.getUser()));
    }

    @Test void rejectsNonOwnedTopicBeforeSavingQuiz() {
        when(topicRepository.findByIdAndUserEmail(99L, EMAIL)).thenReturn(Optional.empty());
        assertThrows(TopicNotFoundException.class, () -> service.createQuiz(99L, request()));
        verifyNoInteractions(quizRepository, questionRepository);
    }

    @Test void takeQuizResponseDoesNotContainCorrectAnswerFields() {
        when(quizRepository.findByIdAndUserEmail(5L, EMAIL)).thenReturn(Optional.of(quiz));
        QuizQuestion question = question(1L, 2);
        when(questionRepository.findByQuizIdOrderByPosition(5L)).thenReturn(List.of(question));
        when(attemptRepository.countByQuizIdAndUserEmail(5L, EMAIL)).thenReturn(0L);
        QuizResponse response = service.getQuiz(5L);
        assertEquals(List.of("A", "B", "C", "D"), response.questions().getFirst().options());
        assertFalse(response.questions().getFirst().toString().contains("correctOptionIndex"));
        assertFalse(response.questions().getFirst().toString().contains("explanation"));
    }

    @Test void scoresAndStoresEveryAnswerOnServer() {
        when(quizRepository.findByIdAndUserEmail(5L, EMAIL)).thenReturn(Optional.of(quiz));
        when(questionRepository.findByQuizIdOrderByPosition(5L)).thenReturn(List.of(question(1L, 0), question(2L, 1)));
        when(attemptRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        QuizAttemptResponse response = service.submitAttempt(5L, attempt(List.of(answer(1, 0), answer(2, 3))));
        assertEquals(1, response.correctCount());
        assertEquals(2, response.questionCount());
        assertEquals(0, response.answers().get(0).correctOptionIndex());
        assertEquals("Explanation", response.answers().get(0).explanation());
        verify(answerRepository).saveAll(argThat(list -> ((List<?>) list).size() == 2));
    }

    @Test void recordsZeroWhenEverySelectedOptionIsWrong() {
        when(quizRepository.findByIdAndUserEmail(5L, EMAIL)).thenReturn(Optional.of(quiz));
        when(questionRepository.findByQuizIdOrderByPosition(5L)).thenReturn(List.of(question(1L, 2)));
        when(attemptRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        QuizAttemptResponse response = service.submitAttempt(5L, attempt(List.of(answer(1, 0))));
        assertEquals(0, response.correctCount());
        assertEquals(1, response.questionCount());
    }

    @Test void rejectsMissingDuplicateOrForeignQuestionAnswersWithoutSavingAttempt() {
        when(quizRepository.findByIdAndUserEmail(5L, EMAIL)).thenReturn(Optional.of(quiz));
        when(questionRepository.findByQuizIdOrderByPosition(5L)).thenReturn(List.of(question(1L, 0), question(2L, 1)));
        assertThrows(InvalidQuizAttemptException.class, () -> service.submitAttempt(5L, attempt(List.of(answer(1, 0)))));
        assertThrows(InvalidQuizAttemptException.class, () -> service.submitAttempt(5L, attempt(List.of(answer(1, 0), answer(1, 1)))));
        assertThrows(InvalidQuizAttemptException.class, () -> service.submitAttempt(5L, attempt(List.of(answer(1, 0), answer(99, 1)))));
        verify(attemptRepository, never()).save(any());
    }

    @Test void locksEditingAfterFirstAttemptAndDoesNotChangeQuiz() {
        when(quizRepository.findByIdAndUserEmail(5L, EMAIL)).thenReturn(Optional.of(quiz));
        when(attemptRepository.countByQuizIdAndUserEmail(5L, EMAIL)).thenReturn(1L);
        assertThrows(QuizLockedException.class, () -> service.updateQuiz(5L, request()));
        verify(quizRepository, never()).save(any());
        verify(questionRepository, never()).deleteByQuizId(any());
    }

    @Test void deletesAnswersBeforeAttemptsQuestionsAndQuiz() {
        when(quizRepository.findByIdAndUserEmail(5L, EMAIL)).thenReturn(Optional.of(quiz));
        service.deleteQuiz(5L);
        InOrder order = inOrder(answerRepository, attemptRepository, questionRepository, quizRepository);
        order.verify(answerRepository).deleteByAttemptQuizId(5L);
        order.verify(attemptRepository).deleteByQuizIdAndUserEmail(5L, EMAIL);
        order.verify(questionRepository).deleteByQuizId(5L);
        order.verify(quizRepository).deleteByIdAndUserEmail(5L, EMAIL);
    }

    private QuizQuestion question(long id, int correct) {
        QuizQuestion q = new QuizQuestion(); q.setQuiz(quiz); q.setPrompt("Question " + id);
        q.setOptionsJson("[\"A\",\"B\",\"C\",\"D\"]"); q.setCorrectOptionIndex(correct);
        q.setExplanation("Explanation"); ReflectionTestUtils.setField(q, "id", id); return q;
    }
    private QuizRequest request() {
        QuizRequest req = new QuizRequest(); req.setTitle("Collections quiz");
        req.setQuestions(java.util.stream.IntStream.range(0, 5).mapToObj(i -> {
            QuizQuestionRequest q = new QuizQuestionRequest(); q.setPrompt("Question " + i);
            q.setOptions(List.of("A", "B", "C", "D")); q.setCorrectOptionIndex(0); return q;
        }).toList()); return req;
    }
    private QuizAnswerRequest answer(long id, int selected) {
        QuizAnswerRequest a = new QuizAnswerRequest(); a.setQuestionId(id); a.setSelectedOptionIndex(selected); return a;
    }
    private QuizAttemptRequest attempt(List<QuizAnswerRequest> answers) {
        QuizAttemptRequest r = new QuizAttemptRequest(); r.setAnswers(answers); return r;
    }
}
