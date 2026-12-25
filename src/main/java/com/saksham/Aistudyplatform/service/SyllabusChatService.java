package com.saksham.Aistudyplatform.service;

import java.util.List;

import org.springframework.data.domain.PageRequest;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import com.saksham.Aistudyplatform.ai.GeminiEmbeddingClient;
import com.saksham.Aistudyplatform.ai.SyllabusAnswerGenerator;
import com.saksham.Aistudyplatform.dto.GeneratedSyllabusAnswer;
import com.saksham.Aistudyplatform.dto.SyllabusChatRequest;
import com.saksham.Aistudyplatform.dto.SyllabusChatResponse;
import com.saksham.Aistudyplatform.dto.SyllabusCitation;
import com.saksham.Aistudyplatform.entity.SyllabusChunk;
import com.saksham.Aistudyplatform.exception.AiGenerationException;
import com.saksham.Aistudyplatform.exception.SyllabusNotFoundException;
import com.saksham.Aistudyplatform.repository.SyllabusChunkRepository;
import com.saksham.Aistudyplatform.repository.SyllabusDocumentRepository;

@Service
public class SyllabusChatService {

    private static final int RETRIEVAL_LIMIT = 5;

    private final SyllabusDocumentRepository syllabusDocumentRepository;
    private final SyllabusChunkRepository syllabusChunkRepository;
    private final SyllabusEmbeddingService syllabusEmbeddingService;
    private final GeminiEmbeddingClient geminiEmbeddingClient;
    private final SyllabusAnswerGenerator syllabusAnswerGenerator;

    public SyllabusChatService(
            SyllabusDocumentRepository syllabusDocumentRepository,
            SyllabusChunkRepository syllabusChunkRepository,
            SyllabusEmbeddingService syllabusEmbeddingService,
            GeminiEmbeddingClient geminiEmbeddingClient,
            SyllabusAnswerGenerator syllabusAnswerGenerator) {
        this.syllabusDocumentRepository = syllabusDocumentRepository;
        this.syllabusChunkRepository = syllabusChunkRepository;
        this.syllabusEmbeddingService = syllabusEmbeddingService;
        this.geminiEmbeddingClient = geminiEmbeddingClient;
        this.syllabusAnswerGenerator = syllabusAnswerGenerator;
    }

    public SyllabusChatResponse ask(Long documentId, SyllabusChatRequest request) {
        String email = SecurityContextHolder.getContext().getAuthentication().getName();
        syllabusDocumentRepository.findByIdAndUserEmail(documentId, email)
                .orElseThrow(() -> new SyllabusNotFoundException(documentId));

        String question = request.getQuestion().trim();
        syllabusEmbeddingService.prepareDocumentForChat(documentId);
        List<float[]> queryEmbeddings = geminiEmbeddingClient.embed(List.of(question));
        if (queryEmbeddings.size() != 1) {
            throw new AiGenerationException("AI service returned an incomplete query embedding");
        }

        List<SyllabusChunk> evidence = syllabusChunkRepository.findNearestForOwner(
                documentId,
                email,
                queryEmbeddings.get(0),
                PageRequest.of(0, RETRIEVAL_LIMIT));
        return buildResponse(question, evidence,
                "I couldn't find relevant information in this PDF to answer that question.");
    }

    public SyllabusChatResponse askAcrossAllDocuments(SyllabusChatRequest request) {
        String email = SecurityContextHolder.getContext().getAuthentication().getName();
        String question = request.getQuestion().trim();
        if (!syllabusEmbeddingService.prepareAllDocumentsForChat()) {
            return new SyllabusChatResponse("Upload a PDF before asking questions about your study materials.",
                    List.of());
        }
        List<float[]> queryEmbeddings = geminiEmbeddingClient.embed(List.of(question));
        if (queryEmbeddings.size() != 1) {
            throw new AiGenerationException("AI service returned an incomplete query embedding");
        }
        List<SyllabusChunk> evidence = syllabusChunkRepository.findNearestAcrossDocumentsForOwner(
                email, queryEmbeddings.get(0), PageRequest.of(0, RETRIEVAL_LIMIT));
        return buildResponse(question, evidence,
                "I couldn't find relevant information in your saved PDFs to answer that question.");
    }

    private SyllabusChatResponse buildResponse(
            String question,
            List<SyllabusChunk> evidence,
            String emptyEvidenceMessage) {
        if (evidence.isEmpty()) {
            return new SyllabusChatResponse(emptyEvidenceMessage, List.of());
        }

        GeneratedSyllabusAnswer generated = syllabusAnswerGenerator.answer(question, evidence);
        List<SyllabusCitation> citations = generated.getCitedChunkIds().stream()
                .map(citedChunkId -> evidence.stream()
                        .filter(chunk -> citedChunkId.equals(chunk.getId()))
                        .findFirst()
                        .orElse(null))
                .filter(java.util.Objects::nonNull)
                .map(chunk -> new SyllabusCitation(chunk.getDocument().getFileName(), chunk.getPageNumber()))
                .distinct()
                .toList();
        String answer = StringUtils.hasText(generated.getAnswer())
                ? generated.getAnswer().trim()
                : "I couldn't find enough information in your saved PDFs to answer that question.";
        return new SyllabusChatResponse(answer, citations);
    }
}
