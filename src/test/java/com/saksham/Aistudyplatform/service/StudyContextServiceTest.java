package com.saksham.Aistudyplatform.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import com.saksham.Aistudyplatform.dto.StudyContextSnapshot;
import com.saksham.Aistudyplatform.entity.Quiz;
import com.saksham.Aistudyplatform.entity.QuizAttempt;
import com.saksham.Aistudyplatform.entity.SyllabusDocument;
import com.saksham.Aistudyplatform.entity.SyllabusPage;
import com.saksham.Aistudyplatform.entity.Topic;
import com.saksham.Aistudyplatform.repository.QuizAttemptRepository;
import com.saksham.Aistudyplatform.repository.SyllabusDocumentRepository;
import com.saksham.Aistudyplatform.repository.TopicRepository;

@ExtendWith(MockitoExtension.class)
class StudyContextServiceTest {

    private static final String OWNER_EMAIL = "learner@example.com";

    @Mock private TopicRepository topicRepository;
    @Mock private SyllabusDocumentRepository syllabusDocumentRepository;
    @Mock private QuizAttemptRepository quizAttemptRepository;

    private StudyContextService service;

    @BeforeEach
    void setUp() {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(OWNER_EMAIL, null, List.of()));
        service = new StudyContextService(topicRepository, syllabusDocumentRepository, quizAttemptRepository);
    }

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void loadsAndMapsOnlyAuthenticatedUsersTopicsSyllabusPagesAndQuizResults() {
        Topic topic = new Topic();
        topic.setSubject("Java");
        topic.setTopic("Collections");
        topic.setImportant(true);

        SyllabusDocument syllabus = new SyllabusDocument();
        syllabus.setFileName("java-syllabus.pdf");
        SyllabusPage page = new SyllabusPage();
        page.setPageNumber(3);
        page.setText("Collections are part of the Java syllabus.");
        syllabus.addPage(page);

        Quiz quiz = new Quiz();
        quiz.setTitle("Collections quiz");
        quiz.setTopic(topic);
        QuizAttempt attempt = new QuizAttempt();
        attempt.setQuiz(quiz);
        attempt.setCorrectCount(4);
        attempt.setQuestionCount(5);

        SyllabusDocument moodleNotes = new SyllabusDocument();
        moodleNotes.setFileName("lecture.pdf");
        moodleNotes.setSourceType("MOODLE");
        moodleNotes.setFileRole("REFERENCE");

        when(topicRepository.findByUserEmail(OWNER_EMAIL)).thenReturn(List.of(topic));
        when(syllabusDocumentRepository.findByUserEmailOrderByCreatedAtDesc(OWNER_EMAIL))
                .thenReturn(List.of(syllabus, moodleNotes));
        when(quizAttemptRepository.findByUserEmailOrderBySubmittedAtDesc(OWNER_EMAIL)).thenReturn(List.of(attempt));

        StudyContextSnapshot context = service.loadCurrentUserContext();

        assertEquals("Java", context.topics().getFirst().subject());
        assertEquals("Collections", context.topics().getFirst().topic());
        assertEquals(true, context.topics().getFirst().important());
        assertEquals(1, context.syllabi().size());
        assertEquals("java-syllabus.pdf", context.syllabi().getFirst().fileName());
        assertEquals(3, context.syllabi().getFirst().pages().getFirst().pageNumber());
        assertEquals("Collections are part of the Java syllabus.",
                context.syllabi().getFirst().pages().getFirst().text());
        assertEquals(4, context.quizAttempts().getFirst().correctCount());
        assertEquals(5, context.quizAttempts().getFirst().questionCount());

        verify(topicRepository).findByUserEmail(OWNER_EMAIL);
        verify(syllabusDocumentRepository).findByUserEmailOrderByCreatedAtDesc(OWNER_EMAIL);
        verify(quizAttemptRepository).findByUserEmailOrderBySubmittedAtDesc(OWNER_EMAIL);
    }

    @Test
    void returnsEmptyContextWhenOwnerHasNoStudyData() {
        when(topicRepository.findByUserEmail(OWNER_EMAIL)).thenReturn(List.of());
        when(syllabusDocumentRepository.findByUserEmailOrderByCreatedAtDesc(OWNER_EMAIL)).thenReturn(List.of());
        when(quizAttemptRepository.findByUserEmailOrderBySubmittedAtDesc(OWNER_EMAIL)).thenReturn(List.of());

        StudyContextSnapshot context = service.loadCurrentUserContext();

        assertEquals(List.of(), context.topics());
        assertEquals(List.of(), context.syllabi());
        assertEquals(List.of(), context.quizAttempts());
    }
}
