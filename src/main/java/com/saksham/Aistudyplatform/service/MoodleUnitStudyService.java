package com.saksham.Aistudyplatform.service;

import java.util.List;

import org.springframework.data.domain.PageRequest;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import com.saksham.Aistudyplatform.ai.GeminiEmbeddingClient;
import com.saksham.Aistudyplatform.ai.NoteGenerator;
import com.saksham.Aistudyplatform.ai.SyllabusAnswerGenerator;
import com.saksham.Aistudyplatform.dto.GeneratedNotePayload;
import com.saksham.Aistudyplatform.dto.GeneratedSyllabusAnswer;
import com.saksham.Aistudyplatform.dto.MoodleUnitWorkspaceResponse;
import com.saksham.Aistudyplatform.dto.NoteResponse;
import com.saksham.Aistudyplatform.dto.SyllabusChatRequest;
import com.saksham.Aistudyplatform.dto.SyllabusChatResponse;
import com.saksham.Aistudyplatform.dto.SyllabusCitation;
import com.saksham.Aistudyplatform.entity.SyllabusChunk;
import com.saksham.Aistudyplatform.exception.AiGenerationException;
import com.saksham.Aistudyplatform.moodle.SyllabusListedTopicExtractor;
import com.saksham.Aistudyplatform.repository.SyllabusChunkRepository;

@Service
public class MoodleUnitStudyService {

    private static final int RETRIEVAL_LIMIT = 5;

    private final MoodleUnitStudyContextStore contextStore;
    private final NoteGenerator noteGenerator;
    private final NoteService noteService;
    private final SyllabusEmbeddingService syllabusEmbeddingService;
    private final GeminiEmbeddingClient geminiEmbeddingClient;
    private final SyllabusChunkRepository syllabusChunkRepository;
    private final SyllabusAnswerGenerator syllabusAnswerGenerator;
    private final MoodleUnitFileService moodleUnitFileService;

    public MoodleUnitStudyService(
            MoodleUnitStudyContextStore contextStore,
            NoteGenerator noteGenerator,
            NoteService noteService,
            SyllabusEmbeddingService syllabusEmbeddingService,
            GeminiEmbeddingClient geminiEmbeddingClient,
            SyllabusChunkRepository syllabusChunkRepository,
            SyllabusAnswerGenerator syllabusAnswerGenerator,
            MoodleUnitFileService moodleUnitFileService) {
        this.contextStore = contextStore;
        this.noteGenerator = noteGenerator;
        this.noteService = noteService;
        this.syllabusEmbeddingService = syllabusEmbeddingService;
        this.geminiEmbeddingClient = geminiEmbeddingClient;
        this.syllabusChunkRepository = syllabusChunkRepository;
        this.syllabusAnswerGenerator = syllabusAnswerGenerator;
        this.moodleUnitFileService = moodleUnitFileService;
    }

    public MoodleUnitWorkspaceResponse unitWorkspace(long topicId) {
        MoodleUnitStudyContext context = contextStore.loadOwnedUnit(topicId);
        List<String> listedTopics = SyllabusListedTopicExtractor.listedTopics(
                context.unitName(), context.syllabusText());
        return new MoodleUnitWorkspaceResponse(
                context.topicId(),
                context.subject(),
                context.unitName(),
                listedTopics,
                moodleUnitFileService.list(topicId));
    }

    public NoteResponse generateUnitNote(long topicId) {
        MoodleUnitStudyContext context = contextStore.loadOwnedUnit(topicId);
        List<String> listedTopics = SyllabusListedTopicExtractor.listedTopics(
                context.unitName(), context.syllabusText());
        GeneratedNotePayload payload = noteGenerator.generate(
                context.subject(), context.unitName(), listedTopics);
        return noteService.saveGeneratedNote(topicId, payload);
    }

    public void generateUnitNoteIfMissing(long topicId) {
        if (!noteService.getNotesByTopic(topicId).isEmpty()) {
            return;
        }
        generateUnitNote(topicId);
    }

    public SyllabusChatResponse askUnitQuestion(long topicId, SyllabusChatRequest request) {
        MoodleUnitStudyContext context = contextStore.loadOwnedUnit(topicId);
        String email = SecurityContextHolder.getContext().getAuthentication().getName();
        String question = request.getQuestion().trim();
        if (!syllabusEmbeddingService.prepareMoodleReferenceDocuments(
                context.siteHost(), context.moodleCourseId(), topicId)) {
            return new SyllabusChatResponse(
                    "No reference material was found for this course.", List.of());
        }
        List<float[]> queryEmbeddings = geminiEmbeddingClient.embed(List.of(question));
        if (queryEmbeddings.size() != 1) {
            throw new AiGenerationException("AI service returned an incomplete query embedding");
        }
        List<SyllabusChunk> evidence = syllabusChunkRepository.findNearestMoodleReferenceForOwner(
                email,
                context.siteHost(),
                context.moodleCourseId(),
                topicId,
                queryEmbeddings.get(0),
                PageRequest.of(0, RETRIEVAL_LIMIT));
        if (evidence.isEmpty()) {
            return new SyllabusChatResponse(
                    "I couldn't find relevant information in this course's reference material to answer that question.",
                    List.of());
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
                : "I couldn't find enough information in this course's reference material to answer that question.";
        return new SyllabusChatResponse(answer, citations);
    }
}
