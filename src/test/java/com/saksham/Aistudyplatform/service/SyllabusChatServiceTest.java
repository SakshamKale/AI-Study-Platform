package com.saksham.Aistudyplatform.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Pageable;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.util.ReflectionTestUtils;

import com.saksham.Aistudyplatform.ai.GeminiEmbeddingClient;
import com.saksham.Aistudyplatform.ai.SyllabusAnswerGenerator;
import com.saksham.Aistudyplatform.dto.GeneratedSyllabusAnswer;
import com.saksham.Aistudyplatform.dto.SyllabusChatRequest;
import com.saksham.Aistudyplatform.dto.SyllabusCitation;
import com.saksham.Aistudyplatform.entity.SyllabusChunk;
import com.saksham.Aistudyplatform.entity.SyllabusDocument;
import com.saksham.Aistudyplatform.repository.SyllabusChunkRepository;
import com.saksham.Aistudyplatform.repository.SyllabusDocumentRepository;

@ExtendWith(MockitoExtension.class)
class SyllabusChatServiceTest {

    private static final String USER_EMAIL = "student@example.com";

    @Mock private SyllabusDocumentRepository documentRepository;
    @Mock private SyllabusChunkRepository chunkRepository;
    @Mock private SyllabusEmbeddingService embeddingService;
    @Mock private GeminiEmbeddingClient embeddingClient;
    @Mock private SyllabusAnswerGenerator answerGenerator;

    private SyllabusChatService chatService;

    @BeforeEach
    void setUp() {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(USER_EMAIL, null, List.of()));
        chatService = new SyllabusChatService(
                documentRepository, chunkRepository, embeddingService, embeddingClient, answerGenerator);
    }

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void searchesAcrossOwnedDocumentsAndReturnsCitationsFromRetrievedChunks() {
        SyllabusDocument document = new SyllabusDocument();
        document.setFileName("java.pdf");
        SyllabusChunk pageTwo = chunk(document, 2, "A class defines a type.");
        SyllabusChunk pageThree = chunk(document, 3, "An object is an instance.");
        ReflectionTestUtils.setField(pageTwo, "id", 22L);
        ReflectionTestUtils.setField(pageThree, "id", 23L);
        GeneratedSyllabusAnswer generated = new GeneratedSyllabusAnswer();
        generated.setAnswer("A class defines a type.");
        generated.setCitedChunkIds(List.of(22L, 99L, 22L));

        when(embeddingClient.embed(List.of("What is a class?"))).thenReturn(List.of(vector()));
        when(embeddingService.prepareAllDocumentsForChat()).thenReturn(true);
        when(chunkRepository.findNearestAcrossDocumentsForOwner(
                eq(USER_EMAIL), org.mockito.ArgumentMatchers.any(float[].class),
                org.mockito.ArgumentMatchers.any(Pageable.class))).thenReturn(List.of(pageTwo, pageThree));
        when(answerGenerator.answer("What is a class?", List.of(pageTwo, pageThree))).thenReturn(generated);

        var response = chatService.askAcrossAllDocuments(request("  What is a class?  "));

        assertEquals("A class defines a type.", response.getAnswer());
        assertEquals(List.of(new SyllabusCitation("java.pdf", 2)), response.getCitations());
        verify(embeddingService).prepareAllDocumentsForChat();
    }

    @Test
    void returnsSafeNoEvidenceAnswerWhenNoOwnedChunksAreFound() {
        when(embeddingService.prepareAllDocumentsForChat()).thenReturn(true);
        when(embeddingClient.embed(List.of("Question?"))).thenReturn(List.of(vector()));
        when(chunkRepository.findNearestAcrossDocumentsForOwner(
                eq(USER_EMAIL), org.mockito.ArgumentMatchers.any(float[].class),
                org.mockito.ArgumentMatchers.any(Pageable.class))).thenReturn(List.of());

        var response = chatService.askAcrossAllDocuments(request("Question?"));

        assertEquals("I couldn't find relevant information in your saved PDFs to answer that question.",
                response.getAnswer());
        assertEquals(List.of(), response.getCitations());
        verify(answerGenerator, never()).answer(org.mockito.ArgumentMatchers.anyString(), anyList());
    }

    @Test
    void doesNotCallGeminiWhenUserHasNoSavedPdfs() {
        when(embeddingService.prepareAllDocumentsForChat()).thenReturn(false);

        var response = chatService.askAcrossAllDocuments(request("Question?"));

        assertEquals("Upload a PDF before asking questions about your study materials.", response.getAnswer());
        verify(embeddingClient, never()).embed(anyList());
        verify(answerGenerator, never()).answer(org.mockito.ArgumentMatchers.anyString(), anyList());
    }

    private SyllabusChatRequest request(String question) {
        SyllabusChatRequest request = new SyllabusChatRequest();
        request.setQuestion(question);
        return request;
    }

    private SyllabusChunk chunk(SyllabusDocument document, int pageNumber, String text) {
        SyllabusChunk chunk = new SyllabusChunk();
        chunk.setDocument(document);
        chunk.setPageNumber(pageNumber);
        chunk.setText(text);
        return chunk;
    }

    private float[] vector() {
        float[] vector = new float[768];
        vector[0] = 1.0f;
        return vector;
    }
}
