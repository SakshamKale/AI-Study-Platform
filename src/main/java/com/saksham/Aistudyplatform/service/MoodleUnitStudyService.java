package com.saksham.Aistudyplatform.service;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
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
import com.saksham.Aistudyplatform.entity.SyllabusDocument;
import com.saksham.Aistudyplatform.entity.SyllabusPage;
import com.saksham.Aistudyplatform.exception.AiGenerationException;
import com.saksham.Aistudyplatform.exception.AiRateLimitException;
import com.saksham.Aistudyplatform.exception.AiTimeoutException;
import com.saksham.Aistudyplatform.moodle.StudyMaterialClassifier;
import com.saksham.Aistudyplatform.moodle.SyllabusListedTopicExtractor;
import com.saksham.Aistudyplatform.repository.SyllabusChunkRepository;
import com.saksham.Aistudyplatform.repository.SyllabusDocumentRepository;

@Service
public class MoodleUnitStudyService {

    private static final Logger LOGGER = LoggerFactory.getLogger(MoodleUnitStudyService.class);
    private static final int RETRIEVAL_LIMIT = 5;
    private static final int STUDY_CONTENT_LIMIT = 12000;
    private static final String PDF_NOT_ENOUGH_INFORMATION =
            "The PDF does not provide enough information to summarize a specific unit.";

    private final MoodleUnitStudyContextStore contextStore;
    private final NoteGenerator noteGenerator;
    private final NoteService noteService;
    private final SyllabusEmbeddingService syllabusEmbeddingService;
    private final GeminiEmbeddingClient geminiEmbeddingClient;
    private final SyllabusChunkRepository syllabusChunkRepository;
    private final SyllabusAnswerGenerator syllabusAnswerGenerator;
    private final MoodleUnitFileService moodleUnitFileService;
    private final SyllabusDocumentRepository syllabusDocumentRepository;

    public MoodleUnitStudyService(
            MoodleUnitStudyContextStore contextStore,
            NoteGenerator noteGenerator,
            NoteService noteService,
            SyllabusEmbeddingService syllabusEmbeddingService,
            GeminiEmbeddingClient geminiEmbeddingClient,
            SyllabusChunkRepository syllabusChunkRepository,
            SyllabusAnswerGenerator syllabusAnswerGenerator,
            MoodleUnitFileService moodleUnitFileService,
            SyllabusDocumentRepository syllabusDocumentRepository) {
        this.contextStore = contextStore;
        this.noteGenerator = noteGenerator;
        this.noteService = noteService;
        this.syllabusEmbeddingService = syllabusEmbeddingService;
        this.geminiEmbeddingClient = geminiEmbeddingClient;
        this.syllabusChunkRepository = syllabusChunkRepository;
        this.syllabusAnswerGenerator = syllabusAnswerGenerator;
        this.moodleUnitFileService = moodleUnitFileService;
        this.syllabusDocumentRepository = syllabusDocumentRepository;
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
        return noteService.saveGeneratedNote(topicId, generateUnitNotePayload(context));
    }

    public void generateUnitNoteIfMissing(long topicId) {
        if (!noteService.getNotesByTopic(topicId).isEmpty()) {
            return;
        }
        generateUnitNote(topicId);
    }

    public SyllabusChatResponse askUnitQuestion(long topicId, SyllabusChatRequest request) {
        MoodleUnitStudyContext context = contextStore.loadOwnedUnit(topicId);
        String question = request.getQuestion().trim();
        boolean summarize = asksToSummarizeUnit(question);
        boolean createNotes = asksToCreateNotes(question);
        if (summarize || createNotes) {
            if (createNotes) {
                NoteResponse note = generateUnitNote(topicId);
                if (summarize) {
                    return new SyllabusChatResponse(formatNotes(note), List.of());
                }
                return new SyllabusChatResponse(
                        "Saved notes for " + context.unitName() + ": " + note.getTitle() + ". " + note.getSummary(),
                        List.of());
            }
            GeneratedNotePayload payload = generateUnitNotePayload(context);
            return new SyllabusChatResponse(formatNotes(payload), List.of());
        }
        String email = SecurityContextHolder.getContext().getAuthentication().getName();
        syllabusEmbeddingService.ignoreNonStudyMoodleReferences(context.siteHost(), context.moodleCourseId());
        List<SyllabusChunk> evidence = new ArrayList<>(syllabusEvidence(context));
        evidence.addAll(studyReferenceEvidence(context, evidence));
        if (evidence.isEmpty()) {
            evidence.addAll(retrieveReferenceEvidence(email, context, topicId, question));
        }
        GeneratedSyllabusAnswer generated = syllabusAnswerGenerator.answerUnitQuestion(
                question,
                context.subject(),
                context.unitName(),
                unitQuestionContext(topicId, context),
                evidence);
        List<SyllabusCitation> citations = generated.getCitedChunkIds() == null
                ? List.of()
                : generated.getCitedChunkIds().stream()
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
                : "Please try that question again.";
        if (answer.equalsIgnoreCase(PDF_NOT_ENOUGH_INFORMATION)) {
            answer = "Please try that question again.";
        }
        return new SyllabusChatResponse(answer, citations);
    }

    static boolean asksToCreateNotes(String question) {
        if (question == null) {
            return false;
        }
        String normalized = question.toLowerCase(Locale.ROOT);
        return normalized.matches(".*\\b(create|generate|make|write|prepare|save)\\b.*\\bnotes?\\b.*")
                || normalized.matches(".*\\bnotes?\\b.*\\b(create|generate|make|write|prepare|save)\\b.*");
    }

    static boolean asksToSummarizeUnit(String question) {
        if (question == null) {
            return false;
        }
        String normalized = question.toLowerCase(Locale.ROOT).trim();
        if (normalized.matches(".*\\b(summarize|summarise)\\b.*\\b(unit|topic|chapter|module|practical)\\b.*")) {
            return true;
        }
        if (normalized.matches(".*\\b(unit|topic|chapter|module|practical)\\b.*\\b(summarize|summarise|summary)\\b.*")) {
            return true;
        }
        if (normalized.matches(".*\\b(give|write|provide)\\b.*\\b(a |an |the )?(full |complete |detailed )?summary\\b.*")) {
            return true;
        }
        return normalized.matches(
                "^(please\\s+|can you\\s+|could you\\s+)?(summarize|summarise)(\\s+it|\\s+this|\\s+that)?[.!?\\s]*$");
    }

    static String formatNotes(NoteResponse note) {
        return formatNotes(
                note.getTitle(),
                note.getSummary(),
                note.getKeyConcepts(),
                note.getExamples(),
                note.getPracticeQuestions(),
                note.getDiagram());
    }

    static String formatNotes(GeneratedNotePayload payload) {
        return formatNotes(
                payload.getTitle(),
                payload.getSummary(),
                payload.getKeyConcepts(),
                payload.getExamples(),
                payload.getPracticeQuestions(),
                payload.getDiagram());
    }

    static String formatNotes(
            String title,
            String summary,
            List<String> keyConcepts,
            List<String> examples,
            List<String> practiceQuestions,
            String diagram) {
        StringBuilder text = new StringBuilder();
        if (StringUtils.hasText(title)) {
            text.append(title.trim()).append("\n\n");
        }
        if (StringUtils.hasText(summary)) {
            text.append(summary.trim()).append('\n');
        }
        appendNoteSection(text, "Key concepts", keyConcepts);
        appendNoteSection(text, "Examples", examples);
        appendNoteSection(text, "Practice questions", practiceQuestions);
        if (StringUtils.hasText(diagram)) {
            if (!text.isEmpty()) {
                text.append('\n');
            }
            text.append("Diagram\n").append(diagram.trim()).append('\n');
        }
        return text.toString().trim();
    }

    private boolean isStudyChunk(SyllabusChunk chunk) {
        SyllabusDocument document = chunk.getDocument();
        if (document == null) {
            return false;
        }
        if (StudyMaterialClassifier.isLearnerUpload(document.getMoodleTopicId())) {
            return true;
        }
        return StudyMaterialClassifier.isStudyMaterial(document.getFileName(), chunk.getText());
    }

    private GeneratedNotePayload generateUnitNotePayload(MoodleUnitStudyContext context) {
        syllabusEmbeddingService.ignoreNonStudyMoodleReferences(context.siteHost(), context.moodleCourseId());
        List<String> listedTopics = SyllabusListedTopicExtractor.listedTopics(
                context.unitName(), context.syllabusText());
        return noteGenerator.generate(
                context.subject(),
                context.unitName(),
                listedTopics,
                studyContent(context));
    }

    private String unitQuestionContext(long topicId, MoodleUnitStudyContext context) {
        StringBuilder text = new StringBuilder();
        List<String> listedTopics = SyllabusListedTopicExtractor.listedTopics(
                context.unitName(), context.syllabusText());
        if (!listedTopics.isEmpty()) {
            text.append("Listed topics: ").append(String.join("; ", listedTopics));
        }
        for (NoteResponse note : noteService.getNotesByTopic(topicId)) {
            append(text, formatNotes(note));
        }
        return text.toString();
    }

    private static void appendNoteSection(StringBuilder text, String heading, List<String> items) {
        if (items == null || items.isEmpty()) {
            return;
        }
        if (!text.isEmpty()) {
            text.append('\n');
        }
        text.append(heading).append('\n');
        for (String item : items) {
            if (StringUtils.hasText(item)) {
                text.append("- ").append(item.trim()).append('\n');
            }
        }
    }

    private List<SyllabusChunk> retrieveReferenceEvidence(
            String email,
            MoodleUnitStudyContext context,
            long topicId,
            String question) {
        try {
            boolean hasStudyReferences = syllabusEmbeddingService.prepareMoodleReferenceDocuments(
                    context.siteHost(), context.moodleCourseId(), topicId);
            if (!hasStudyReferences) {
                return List.of();
            }
            List<float[]> queryEmbeddings = geminiEmbeddingClient.embed(List.of(question));
            if (queryEmbeddings.size() != 1) {
                throw new AiGenerationException("AI service returned an incomplete query embedding");
            }
            return syllabusChunkRepository.findNearestMoodleReferenceForOwner(
                    email,
                    context.siteHost(),
                    context.moodleCourseId(),
                    topicId,
                    queryEmbeddings.get(0),
                    PageRequest.of(0, RETRIEVAL_LIMIT)).stream()
                    .filter(this::isStudyChunk)
                    .toList();
        } catch (AiGenerationException | AiRateLimitException | AiTimeoutException exception) {
            LOGGER.warn(
                    "Skipping embedding retrieval for unit chat: {}",
                    exception.getClass().getSimpleName());
            return List.of();
        }
    }

    private List<SyllabusChunk> syllabusEvidence(MoodleUnitStudyContext context) {
        return pageEvidence(context, "SYLLABUS", List.of());
    }

    private List<SyllabusChunk> studyReferenceEvidence(
            MoodleUnitStudyContext context,
            List<SyllabusChunk> existingEvidence) {
        return pageEvidence(context, "REFERENCE", existingEvidence);
    }

    private List<SyllabusChunk> pageEvidence(
            MoodleUnitStudyContext context,
            String fileRole,
            List<SyllabusChunk> existingEvidence) {
        String email = SecurityContextHolder.getContext().getAuthentication().getName();
        List<SyllabusChunk> evidence = new ArrayList<>();
        long syntheticId = existingEvidence.stream()
                .map(SyllabusChunk::getId)
                .filter(java.util.Objects::nonNull)
                .mapToLong(Long::longValue)
                .max()
                .orElse(0L) + 1;
        int usedCharacters = existingEvidence.stream()
                .map(SyllabusChunk::getText)
                .filter(StringUtils::hasText)
                .mapToInt(String::length)
                .sum();
        for (SyllabusDocument document : courseDocuments(email, context)) {
            if (!fileRole.equals(document.getFileRole()) || document.getPages() == null) {
                continue;
            }
            if ("REFERENCE".equals(fileRole)) {
                if (document.getMoodleTopicId() != null && document.getMoodleTopicId() != context.topicId()) {
                    continue;
                }
                String documentText = documentText(document);
                if (!StudyMaterialClassifier.isLearnerUpload(document.getMoodleTopicId())
                        && StudyMaterialClassifier.isNonStudyMaterial(document.getFileName(), documentText)) {
                    continue;
                }
            }
            for (SyllabusPage page : document.getPages()) {
                if (page.getText() == null || page.getText().isBlank() || usedCharacters >= STUDY_CONTENT_LIMIT) {
                    continue;
                }
                int remaining = STUDY_CONTENT_LIMIT - usedCharacters;
                String text = page.getText().length() <= remaining
                        ? page.getText()
                        : page.getText().substring(0, remaining);
                SyllabusChunk chunk = new SyllabusChunk();
                chunk.setId(syntheticId++);
                chunk.setDocument(document);
                chunk.setPageNumber(page.getPageNumber());
                chunk.setText(text);
                evidence.add(chunk);
                usedCharacters += text.length();
            }
        }
        return evidence;
    }

    private String studyContent(MoodleUnitStudyContext context) {
        String email = SecurityContextHolder.getContext().getAuthentication().getName();
        StringBuilder text = new StringBuilder();
        append(text, context.syllabusText());
        for (SyllabusDocument document : courseDocuments(email, context)) {
            if (!"REFERENCE".equals(document.getFileRole())) {
                continue;
            }
            if (document.getMoodleTopicId() != null && document.getMoodleTopicId() != context.topicId()) {
                continue;
            }
            String documentText = documentText(document);
            if (!StudyMaterialClassifier.isLearnerUpload(document.getMoodleTopicId())
                    && StudyMaterialClassifier.isNonStudyMaterial(document.getFileName(), documentText)) {
                continue;
            }
            append(text, document.getFileName() + "\n" + documentText);
        }
        return text.toString();
    }

    private List<SyllabusDocument> courseDocuments(String email, MoodleUnitStudyContext context) {
        return syllabusDocumentRepository
                .findByUserEmailAndSourceTypeAndMoodleSiteHostAndMoodleCourseIdOrderByFileNameAsc(
                        email, "MOODLE", context.siteHost(), context.moodleCourseId());
    }

    private String documentText(SyllabusDocument document) {
        if (document.getPages() == null) {
            return "";
        }
        StringBuilder text = new StringBuilder();
        for (SyllabusPage page : document.getPages()) {
            append(text, page.getText());
        }
        return text.toString();
    }

    private void append(StringBuilder text, String value) {
        if (value == null || value.isBlank() || text.length() >= STUDY_CONTENT_LIMIT) {
            return;
        }
        if (!text.isEmpty()) {
            text.append('\n');
        }
        int remaining = STUDY_CONTENT_LIMIT - text.length();
        text.append(value.length() <= remaining ? value : value.substring(0, remaining));
    }
}
