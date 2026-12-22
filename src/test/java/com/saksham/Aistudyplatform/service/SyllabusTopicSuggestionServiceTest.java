package com.saksham.Aistudyplatform.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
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

import com.saksham.Aistudyplatform.ai.TopicSuggester;
import com.saksham.Aistudyplatform.dto.SyllabusPageResponse;
import com.saksham.Aistudyplatform.dto.SyllabusTopicSuggestion;
import com.saksham.Aistudyplatform.dto.SyllabusTopicSuggestionRequest;
import com.saksham.Aistudyplatform.entity.SyllabusDocument;
import com.saksham.Aistudyplatform.entity.SyllabusPage;
import com.saksham.Aistudyplatform.exception.SyllabusNotFoundException;
import com.saksham.Aistudyplatform.repository.SyllabusDocumentRepository;

@ExtendWith(MockitoExtension.class)
class SyllabusTopicSuggestionServiceTest {

    private static final String USER_EMAIL = "student@example.com";

    @Mock
    private SyllabusDocumentRepository syllabusDocumentRepository;

    @Mock
    private TopicSuggester topicSuggester;

    private SyllabusTopicSuggestionService service;

    @BeforeEach
    void setUp() {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(USER_EMAIL, null, List.of()));
        service = new SyllabusTopicSuggestionService(syllabusDocumentRepository, topicSuggester);
    }

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void ownedDocumentIsLoadedBeforeGeminiAndSuggestionsAreReturned() {
        SyllabusDocument document = documentWithPages();
        when(syllabusDocumentRepository.findByIdAndUserEmail(12L, USER_EMAIL))
                .thenReturn(Optional.of(document));
        when(topicSuggester.suggest(eq("Java"), any()))
                .thenReturn(List.of(new SyllabusTopicSuggestion("Inheritance", List.of(2))));

        SyllabusTopicSuggestionRequest request = request("  Java  ");
        var response = service.suggest(12L, request);

        assertEquals("Java", response.getSubject());
        assertEquals("Inheritance", response.getSuggestions().get(0).getTopic());

        ArgumentCaptor<List<SyllabusPageResponse>> pages = ArgumentCaptor.forClass(List.class);
        verify(topicSuggester).suggest(eq("Java"), pages.capture());
        assertEquals(2, pages.getValue().size());
        assertEquals("Classes", pages.getValue().get(0).getText());
    }

    @Test
    void missingOrNonOwnedDocumentReturnsNotFoundWithoutCallingGemini() {
        when(syllabusDocumentRepository.findByIdAndUserEmail(99L, USER_EMAIL))
                .thenReturn(Optional.empty());

        assertThrows(SyllabusNotFoundException.class,
                () -> service.suggest(99L, request("Java")));
        verify(topicSuggester, never()).suggest(any(), any());
    }

    @Test
    void GeminiFailurePropagatesWithoutAnyPersistenceOperation() {
        when(syllabusDocumentRepository.findByIdAndUserEmail(12L, USER_EMAIL))
                .thenReturn(Optional.of(documentWithPages()));
        when(topicSuggester.suggest(any(), any()))
                .thenThrow(new RuntimeException("AI failed"));

        assertThrows(RuntimeException.class,
                () -> service.suggest(12L, request("Java")));
        verify(syllabusDocumentRepository, never()).save(any());
    }

    private SyllabusTopicSuggestionRequest request(String subject) {
        SyllabusTopicSuggestionRequest request = new SyllabusTopicSuggestionRequest();
        request.setSubject(subject);
        return request;
    }

    private SyllabusDocument documentWithPages() {
        SyllabusDocument document = new SyllabusDocument();

        SyllabusPage first = new SyllabusPage();
        first.setPageNumber(1);
        first.setText("Classes");
        document.addPage(first);
        SyllabusPage second = new SyllabusPage();
        second.setPageNumber(2);
        second.setText("Inheritance");
        document.addPage(second);
        return document;
    }
}
