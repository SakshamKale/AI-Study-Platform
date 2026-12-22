package com.saksham.Aistudyplatform.service;

import java.util.List;

import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;

import com.saksham.Aistudyplatform.ai.TopicSuggester;
import com.saksham.Aistudyplatform.dto.SyllabusPageResponse;
import com.saksham.Aistudyplatform.dto.SyllabusTopicSuggestion;
import com.saksham.Aistudyplatform.dto.SyllabusTopicSuggestionRequest;
import com.saksham.Aistudyplatform.dto.SyllabusTopicSuggestionResponse;
import com.saksham.Aistudyplatform.entity.SyllabusDocument;
import com.saksham.Aistudyplatform.exception.SyllabusNotFoundException;
import com.saksham.Aistudyplatform.repository.SyllabusDocumentRepository;

@Service
public class SyllabusTopicSuggestionService {

    private final SyllabusDocumentRepository syllabusDocumentRepository;
    private final TopicSuggester topicSuggester;

    public SyllabusTopicSuggestionService(
            SyllabusDocumentRepository syllabusDocumentRepository,
            TopicSuggester topicSuggester) {
        this.syllabusDocumentRepository = syllabusDocumentRepository;
        this.topicSuggester = topicSuggester;
    }

    public SyllabusTopicSuggestionResponse suggest(
            Long documentId,
            SyllabusTopicSuggestionRequest request) {
        String email = SecurityContextHolder.getContext().getAuthentication().getName();
        SyllabusDocument document = syllabusDocumentRepository.findByIdAndUserEmail(documentId, email)
                .orElseThrow(() -> new SyllabusNotFoundException(documentId));

        String subject = request.getSubject().trim();
        List<SyllabusPageResponse> pages = document.getPages().stream()
                .map(page -> new SyllabusPageResponse(page.getPageNumber(), page.getText()))
                .toList();
        List<SyllabusTopicSuggestion> suggestions = topicSuggester.suggest(subject, pages);

        return new SyllabusTopicSuggestionResponse(document.getId(), subject, suggestions);
    }
}
