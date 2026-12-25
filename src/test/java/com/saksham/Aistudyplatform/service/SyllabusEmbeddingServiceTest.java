package com.saksham.Aistudyplatform.service;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import com.saksham.Aistudyplatform.ai.AiProperties;
import com.saksham.Aistudyplatform.ai.GeminiEmbeddingClient;
import com.saksham.Aistudyplatform.entity.SyllabusChunk;
import com.saksham.Aistudyplatform.entity.SyllabusDocument;
import com.saksham.Aistudyplatform.exception.SyllabusNotFoundException;
import com.saksham.Aistudyplatform.repository.SyllabusChunkRepository;
import com.saksham.Aistudyplatform.repository.SyllabusDocumentRepository;

@ExtendWith(MockitoExtension.class)
class SyllabusEmbeddingServiceTest {

    private static final String USER_EMAIL = "student@example.com";

    @Mock
    private SyllabusDocumentRepository documentRepository;

    @Mock
    private SyllabusChunkRepository chunkRepository;

    @Mock
    private GeminiEmbeddingClient embeddingClient;

    private SyllabusEmbeddingService embeddingService;

    @BeforeEach
    void setUp() {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(USER_EMAIL, null, List.of()));
        AiProperties properties = new AiProperties();
        properties.setEmbeddingBatchSize(1);
        embeddingService = new SyllabusEmbeddingService(
                documentRepository, chunkRepository, embeddingClient, properties);
    }

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void preparesOnlyOwnedUnembeddedChunksAndSavesTheirVectors() {
        SyllabusDocument document = document("java.pdf");
        SyllabusChunk chunk = chunk(document, 1, "Classes and objects");
        when(documentRepository.findByIdAndUserEmail(7L, USER_EMAIL)).thenReturn(Optional.of(document));
        when(chunkRepository
                .findByDocument_IdAndDocument_User_EmailAndEmbeddingIsNullOrderByPageNumberAscChunkIndexAsc(
                        7L, USER_EMAIL))
                .thenReturn(List.of(chunk));
        when(embeddingClient.embed(List.of("title: java.pdf | text: Classes and objects")))
                .thenReturn(List.of(new float[] {0.25f, 0.75f}));

        embeddingService.prepareDocumentForChat(7L);

        assertArrayEquals(new float[] {0.25f, 0.75f}, chunk.getEmbedding());
        verify(chunkRepository).saveAll(List.of(chunk));
    }

    @Test
    void rejectsMissingOrNonOwnedDocumentBeforeCallingGemini() {
        when(documentRepository.findByIdAndUserEmail(99L, USER_EMAIL)).thenReturn(Optional.empty());

        assertThrows(SyllabusNotFoundException.class,
                () -> embeddingService.prepareDocumentForChat(99L));

        verify(chunkRepository, never())
                .findByDocument_IdAndDocument_User_EmailAndEmbeddingIsNullOrderByPageNumberAscChunkIndexAsc(
                        99L, USER_EMAIL);
        verify(embeddingClient, never()).embed(anyList());
    }

    @Test
    void skipsGeminiWhenEveryOwnedChunkAlreadyHasAnEmbedding() {
        when(documentRepository.findByIdAndUserEmail(7L, USER_EMAIL))
                .thenReturn(Optional.of(document("java.pdf")));
        when(chunkRepository
                .findByDocument_IdAndDocument_User_EmailAndEmbeddingIsNullOrderByPageNumberAscChunkIndexAsc(
                        7L, USER_EMAIL))
                .thenReturn(List.of());

        embeddingService.prepareDocumentForChat(7L);

        verify(embeddingClient, never()).embed(anyList());
        verify(chunkRepository, never()).saveAll(anyList());
    }

    private SyllabusDocument document(String fileName) {
        SyllabusDocument document = new SyllabusDocument();
        ReflectionTestUtils.setField(document, "id", 7L);
        document.setFileName(fileName);
        return document;
    }

    private SyllabusChunk chunk(SyllabusDocument document, int pageNumber, String text) {
        SyllabusChunk chunk = new SyllabusChunk();
        chunk.setDocument(document);
        chunk.setPageNumber(pageNumber);
        chunk.setText(text);
        return chunk;
    }
}
