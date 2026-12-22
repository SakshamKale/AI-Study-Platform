package com.saksham.Aistudyplatform.dto;

import java.util.List;

public class SyllabusTopicSuggestionResponse {

    private final Long documentId;
    private final String subject;
    private final List<SyllabusTopicSuggestion> suggestions;

    public SyllabusTopicSuggestionResponse(
            Long documentId,
            String subject,
            List<SyllabusTopicSuggestion> suggestions) {
        this.documentId = documentId;
        this.subject = subject;
        this.suggestions = List.copyOf(suggestions);
    }

    public Long getDocumentId() {
        return documentId;
    }

    public String getSubject() {
        return subject;
    }

    public List<SyllabusTopicSuggestion> getSuggestions() {
        return suggestions;
    }
}
