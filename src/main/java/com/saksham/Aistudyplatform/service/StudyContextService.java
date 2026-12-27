package com.saksham.Aistudyplatform.service;

import java.util.List;

import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.saksham.Aistudyplatform.dto.StudyContextSnapshot;
import com.saksham.Aistudyplatform.dto.StudyQuizPerformanceContext;
import com.saksham.Aistudyplatform.dto.StudySyllabusContext;
import com.saksham.Aistudyplatform.dto.StudySyllabusPageContext;
import com.saksham.Aistudyplatform.dto.StudyTopicContext;
import com.saksham.Aistudyplatform.entity.QuizAttempt;
import com.saksham.Aistudyplatform.entity.SyllabusDocument;
import com.saksham.Aistudyplatform.entity.Topic;
import com.saksham.Aistudyplatform.repository.QuizAttemptRepository;
import com.saksham.Aistudyplatform.repository.SyllabusDocumentRepository;
import com.saksham.Aistudyplatform.repository.TopicRepository;

@Service
public class StudyContextService {

    private final TopicRepository topicRepository;
    private final SyllabusDocumentRepository syllabusDocumentRepository;
    private final QuizAttemptRepository quizAttemptRepository;

    public StudyContextService(
            TopicRepository topicRepository,
            SyllabusDocumentRepository syllabusDocumentRepository,
            QuizAttemptRepository quizAttemptRepository) {
        this.topicRepository = topicRepository;
        this.syllabusDocumentRepository = syllabusDocumentRepository;
        this.quizAttemptRepository = quizAttemptRepository;
    }

    @Transactional(readOnly = true)
    public StudyContextSnapshot loadCurrentUserContext() {
        String email = SecurityContextHolder.getContext().getAuthentication().getName();

        List<StudyTopicContext> topics = topicRepository.findByUserEmail(email).stream()
                .map(this::toTopicContext)
                .toList();
        List<StudySyllabusContext> syllabi = syllabusDocumentRepository
                .findByUserEmailOrderByCreatedAtDesc(email).stream()
                .filter(SyllabusDocument::isUploadedDocument)
                .map(this::toSyllabusContext)
                .toList();
        List<StudyQuizPerformanceContext> quizAttempts = quizAttemptRepository
                .findByUserEmailOrderBySubmittedAtDesc(email).stream()
                .map(this::toQuizPerformanceContext)
                .toList();

        return new StudyContextSnapshot(topics, syllabi, quizAttempts);
    }

    private StudyTopicContext toTopicContext(Topic topic) {
        return new StudyTopicContext(topic.getId(), topic.getSubject(), topic.getTopic(), topic.isImportant());
    }

    private StudySyllabusContext toSyllabusContext(SyllabusDocument document) {
        List<StudySyllabusPageContext> pages = document.getPages().stream()
                .map(page -> new StudySyllabusPageContext(page.getPageNumber(), page.getText()))
                .toList();
        return new StudySyllabusContext(document.getId(), document.getFileName(), pages);
    }

    private StudyQuizPerformanceContext toQuizPerformanceContext(QuizAttempt attempt) {
        Topic topic = attempt.getQuiz().getTopic();
        return new StudyQuizPerformanceContext(
                attempt.getQuiz().getId(),
                topic.getSubject(),
                topic.getTopic(),
                attempt.getCorrectCount(),
                attempt.getQuestionCount(),
                attempt.getSubmittedAt());
    }
}
