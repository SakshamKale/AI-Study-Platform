package com.saksham.Aistudyplatform.service;

import java.util.List;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import com.saksham.Aistudyplatform.ai.AiProperties;
import com.saksham.Aistudyplatform.ai.GeminiEmbeddingClient;
import com.saksham.Aistudyplatform.entity.SyllabusChunk;
import com.saksham.Aistudyplatform.entity.SyllabusDocument;
import com.saksham.Aistudyplatform.exception.AiGenerationException;
import com.saksham.Aistudyplatform.exception.SyllabusNotFoundException;
import com.saksham.Aistudyplatform.repository.SyllabusChunkRepository;
import com.saksham.Aistudyplatform.repository.SyllabusDocumentRepository;

@Service
public class SyllabusEmbeddingService {

    private final SyllabusDocumentRepository syllabusDocumentRepository;
    private final SyllabusChunkRepository syllabusChunkRepository;
    private final GeminiEmbeddingClient geminiEmbeddingClient;
    private final AiProperties aiProperties;

    public SyllabusEmbeddingService(
            SyllabusDocumentRepository syllabusDocumentRepository,
            SyllabusChunkRepository syllabusChunkRepository,
            GeminiEmbeddingClient geminiEmbeddingClient,
            AiProperties aiProperties) {
        this.syllabusDocumentRepository = syllabusDocumentRepository;
        this.syllabusChunkRepository = syllabusChunkRepository;
        this.geminiEmbeddingClient = geminiEmbeddingClient;
        this.aiProperties = aiProperties;
    }

    public void prepareDocumentForChat(Long documentId) {
        String email = authenticatedEmail();
        SyllabusDocument document = syllabusDocumentRepository.findByIdAndUserEmail(documentId, email)
                .orElseThrow(() -> new SyllabusNotFoundException(documentId));

        embedMissingChunks(document, email);
    }

    public boolean prepareAllDocumentsForChat() {
        String email = authenticatedEmail();
        List<SyllabusDocument> documents = syllabusDocumentRepository.findByUserEmailOrderByCreatedAtDesc(email).stream()
                .filter(SyllabusDocument::isUploadedDocument)
                .toList();
        for (SyllabusDocument document : documents) {
            embedMissingChunks(document, email);
        }
        return !documents.isEmpty();
    }

    public boolean prepareMoodleReferenceDocuments(String siteHost, long moodleCourseId, long topicId) {
        String email = authenticatedEmail();
        List<SyllabusDocument> documents = syllabusDocumentRepository
                .findByUserEmailAndSourceTypeAndMoodleSiteHostAndMoodleCourseIdOrderByFileNameAsc(
                        email, "MOODLE", siteHost, moodleCourseId)
                .stream()
                .filter(document -> "REFERENCE".equals(document.getFileRole()))
                .filter(document -> document.getMoodleTopicId() == null
                        || document.getMoodleTopicId() == topicId)
                .toList();
        for (SyllabusDocument document : documents) {
            embedMissingChunks(document, email);
        }
        return !documents.isEmpty();
    }

    private void embedMissingChunks(SyllabusDocument document, String email) {
        List<SyllabusChunk> chunks = syllabusChunkRepository
                .findByDocument_IdAndDocument_User_EmailAndEmbeddingIsNullOrderByPageNumberAscChunkIndexAsc(
                        document.getId(), email);
        if (chunks.isEmpty()) {
            return;
        }

        int batchSize = Math.max(1, aiProperties.getEmbeddingBatchSize());
        for (int start = 0; start < chunks.size(); start += batchSize) {
            int end = Math.min(start + batchSize, chunks.size());
            List<SyllabusChunk> batch = chunks.subList(start, end);
            List<String> inputs = batch.stream()
                    .map(chunk -> documentInput(document.getFileName(), chunk.getText()))
                    .toList();
            List<float[]> embeddings = geminiEmbeddingClient.embed(inputs);
            if (embeddings.size() != batch.size()) {
                throw new AiGenerationException("AI service returned an incomplete embedding batch");
            }

            for (int index = 0; index < batch.size(); index++) {
                batch.get(index).setEmbedding(embeddings.get(index));
            }
            syllabusChunkRepository.saveAll(batch);
        }
    }

    private String documentInput(String title, String text) {
        String safeTitle = StringUtils.hasText(title) ? title : "none";
        return "title: " + safeTitle + " | text: " + text;
    }

    private String authenticatedEmail() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        return authentication.getName();
    }
}
