package com.saksham.Aistudyplatform.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Pageable;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.util.ReflectionTestUtils;

import com.saksham.Aistudyplatform.ai.GeminiEmbeddingClient;
import com.saksham.Aistudyplatform.ai.NoteGenerator;
import com.saksham.Aistudyplatform.ai.SyllabusAnswerGenerator;
import com.saksham.Aistudyplatform.dto.GeneratedNotePayload;
import com.saksham.Aistudyplatform.dto.GeneratedSyllabusAnswer;
import com.saksham.Aistudyplatform.dto.NoteResponse;
import com.saksham.Aistudyplatform.dto.SyllabusChatRequest;
import com.saksham.Aistudyplatform.entity.NoteSource;
import com.saksham.Aistudyplatform.entity.SyllabusChunk;
import com.saksham.Aistudyplatform.entity.SyllabusDocument;
import com.saksham.Aistudyplatform.entity.SyllabusPage;
import com.saksham.Aistudyplatform.exception.TopicNotFoundException;
import com.saksham.Aistudyplatform.repository.SyllabusChunkRepository;
import com.saksham.Aistudyplatform.repository.SyllabusDocumentRepository;

@ExtendWith(MockitoExtension.class)
class MoodleUnitStudyServiceTest {

    private static final String EMAIL = "student@example.com";

    @Mock private MoodleUnitStudyContextStore contextStore;
    @Mock private NoteGenerator noteGenerator;
    @Mock private NoteService noteService;
    @Mock private SyllabusEmbeddingService syllabusEmbeddingService;
    @Mock private GeminiEmbeddingClient geminiEmbeddingClient;
    @Mock private SyllabusChunkRepository syllabusChunkRepository;
    @Mock private SyllabusAnswerGenerator syllabusAnswerGenerator;
    @Mock private MoodleUnitFileService moodleUnitFileService;
    @Mock private SyllabusDocumentRepository syllabusDocumentRepository;

    private MoodleUnitStudyService service;

    @BeforeEach
    void setUp() {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(EMAIL, null, List.of()));
        service = new MoodleUnitStudyService(
                contextStore,
                noteGenerator,
                noteService,
                syllabusEmbeddingService,
                geminiEmbeddingClient,
                syllabusChunkRepository,
                syllabusAnswerGenerator,
                moodleUnitFileService,
                syllabusDocumentRepository);
    }

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void generatesANoteFromTheUnitNameListedTopicsAndStudyContent() {
        String syllabus = """
                Unit 1: Introduction
                arrays
                loops
                This long syllabus paragraph is course file text and must stay out of the note prompt because it is not a listed topic name.
                Unit 2: Collections
                lists
                """;
        when(contextStore.loadOwnedUnit(21L)).thenReturn(new MoodleUnitStudyContext(
                21L, "Java Programming", "Introduction", "moodle.example.edu", 12L, syllabus));
        when(syllabusDocumentRepository
                .findByUserEmailAndSourceTypeAndMoodleSiteHostAndMoodleCourseIdOrderByFileNameAsc(
                        EMAIL, "MOODLE", "moodle.example.edu", 12L))
                .thenReturn(List.of(
                        document("REFERENCE", "week1.pdf", null, "Arrays store items in order."),
                        document("REFERENCE", "Defaulter List.pdf", null, "UNIQUE_DEFAULTER_TOKEN student names"),
                        document("SYLLABUS", "syllabus.pdf", null, "Unit 1: Introduction")));
        GeneratedNotePayload payload = new GeneratedNotePayload();
        when(noteGenerator.generate(eq("Java Programming"), eq("Introduction"), anyList(), anyString()))
                .thenReturn(payload);
        when(noteService.saveGeneratedNote(21L, payload)).thenReturn(new NoteResponse(
                8L, 21L, "Introduction", "Summary", List.of("A"), List.of("B"), List.of("C"),
                null, NoteSource.AI, null, null));

        NoteResponse response = service.generateUnitNote(21L);

        assertEquals("Introduction", response.getTitle());
        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<String>> topics = ArgumentCaptor.forClass(List.class);
        ArgumentCaptor<String> studyContent = ArgumentCaptor.forClass(String.class);
        verify(noteGenerator).generate(eq("Java Programming"), eq("Introduction"), topics.capture(), studyContent.capture());
        assertEquals(List.of("arrays", "loops"), topics.getValue());
        assertTrue(studyContent.getValue().contains("Arrays store items in order."));
        assertFalse(studyContent.getValue().contains("UNIQUE_DEFAULTER_TOKEN"));
        verify(noteGenerator, never()).generate("Java Programming", "Introduction");
    }

    @Test
    void skipsAutomaticNoteGenerationWhenTheUnitAlreadyHasANote() {
        when(noteService.getNotesByTopic(21L)).thenReturn(List.of(new NoteResponse(
                8L, 21L, "Introduction", "Summary", List.of("A"), List.of("B"), List.of("C"),
                null, NoteSource.AI, null, null)));

        service.generateUnitNoteIfMissing(21L);

        verify(noteGenerator, never()).generate(any(), any(), anyList(), anyString());
        verify(contextStore, never()).loadOwnedUnit(21L);
    }

    @Test
    void missingOrForeignUnitDoesNotCallTheNoteGenerator() {
        when(contextStore.loadOwnedUnit(99L)).thenThrow(new TopicNotFoundException(99L));

        assertThrows(TopicNotFoundException.class, () -> service.generateUnitNote(99L));
        verify(noteGenerator, never()).generate(any(), any(), anyList(), anyString());
    }

    @Test
    void unitChatRetrievesOnlyThatCourseReferenceChunks() {
        when(contextStore.loadOwnedUnit(21L)).thenReturn(new MoodleUnitStudyContext(
                21L, "Java Programming", "Introduction", "moodle.example.edu", 12L, "Unit 1: Introduction"));
        when(syllabusDocumentRepository
                .findByUserEmailAndSourceTypeAndMoodleSiteHostAndMoodleCourseIdOrderByFileNameAsc(
                        EMAIL, "MOODLE", "moodle.example.edu", 12L))
                .thenReturn(List.of());
        when(syllabusEmbeddingService.prepareMoodleReferenceDocuments("moodle.example.edu", 12L, 21L)).thenReturn(true);
        when(geminiEmbeddingClient.embed(List.of("What is an array?"))).thenReturn(List.of(new float[] {0.1f}));
        SyllabusDocument document = new SyllabusDocument();
        document.setFileName("week1.pdf");
        document.setFileRole("REFERENCE");
        SyllabusChunk chunk = new SyllabusChunk();
        ReflectionTestUtils.setField(chunk, "id", 5L);
        chunk.setDocument(document);
        chunk.setPageNumber(2);
        chunk.setText("An array stores items.");
        SyllabusDocument defaulter = new SyllabusDocument();
        defaulter.setFileName("CG_Div_A.pdf");
        defaulter.setFileRole("REFERENCE");
        SyllabusChunk defaulterChunk = new SyllabusChunk();
        ReflectionTestUtils.setField(defaulterChunk, "id", 6L);
        defaulterChunk.setDocument(defaulter);
        defaulterChunk.setPageNumber(1);
        defaulterChunk.setText("Computer Graphics Defaulter List Division A UNIQUE_DEFAULTER_TOKEN");
        when(syllabusChunkRepository.findNearestMoodleReferenceForOwner(
                eq(EMAIL), eq("moodle.example.edu"), eq(12L), eq(21L), any(), any(Pageable.class)))
                .thenReturn(List.of(chunk, defaulterChunk));
        GeneratedSyllabusAnswer generated = new GeneratedSyllabusAnswer();
        generated.setAnswer("An array stores items.");
        generated.setCitedChunkIds(List.of(5L));
        when(syllabusAnswerGenerator.answer(eq("What is an array?"), eq(List.of(chunk)))).thenReturn(generated);

        SyllabusChatRequest request = new SyllabusChatRequest();
        request.setQuestion("What is an array?");
        var response = service.askUnitQuestion(21L, request);

        assertEquals("An array stores items.", response.getAnswer());
        assertEquals("week1.pdf", response.getCitations().get(0).fileName());
        verify(syllabusChunkRepository).findNearestMoodleReferenceForOwner(
                eq(EMAIL), eq("moodle.example.edu"), eq(12L), eq(21L), any(), any(Pageable.class));
        verify(syllabusChunkRepository, never()).findNearestAcrossDocumentsForOwner(any(), any(), any());
        verify(syllabusAnswerGenerator).answer(eq("What is an array?"), eq(List.of(chunk)));
    }

    @Test
    void unitChatUsesSavedSyllabusAndNotesWithoutANewEmbeddingCall() {
        when(contextStore.loadOwnedUnit(21L)).thenReturn(new MoodleUnitStudyContext(
                21L, "Java Programming", "Introduction", "moodle.example.edu", 12L, "Unit 1: Introduction"));
        when(syllabusDocumentRepository
                .findByUserEmailAndSourceTypeAndMoodleSiteHostAndMoodleCourseIdOrderByFileNameAsc(
                        EMAIL, "MOODLE", "moodle.example.edu", 12L))
                .thenReturn(List.of(
                        document("SYLLABUS", "syllabus.pdf", null, "An array stores items in order."),
                        document("REFERENCE", "week1.pdf", 21L, "Arrays have a fixed length."),
                        document("REFERENCE", "Defaulter List.pdf", null, "UNIQUE_DEFAULTER_TOKEN student names")));
        GeneratedSyllabusAnswer generated = new GeneratedSyllabusAnswer();
        generated.setAnswer("An array stores items in order.");
        generated.setCitedChunkIds(List.of(1L));
        when(syllabusAnswerGenerator.answer(eq("What is an array?"), anyList())).thenReturn(generated);

        SyllabusChatRequest request = new SyllabusChatRequest();
        request.setQuestion("What is an array?");
        var response = service.askUnitQuestion(21L, request);

        assertEquals("An array stores items in order.", response.getAnswer());
        assertEquals("syllabus.pdf", response.getCitations().get(0).fileName());
        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<SyllabusChunk>> evidence = ArgumentCaptor.forClass(List.class);
        verify(syllabusAnswerGenerator).answer(eq("What is an array?"), evidence.capture());
        assertTrue(evidence.getValue().stream().anyMatch(chunk -> chunk.getText().contains("Arrays have a fixed length.")));
        assertFalse(evidence.getValue().stream().anyMatch(chunk -> chunk.getText().contains("UNIQUE_DEFAULTER_TOKEN")));
        verify(geminiEmbeddingClient, never()).embed(anyList());
        verify(syllabusEmbeddingService, never()).prepareMoodleReferenceDocuments(anyString(), eq(12L), eq(21L));
        verify(syllabusChunkRepository, never()).findNearestMoodleReferenceForOwner(
                anyString(), anyString(), eq(12L), eq(21L), any(), any(Pageable.class));
    }

    @Test
    void askingToCreateNotesSavesAUnitNote() {
        when(contextStore.loadOwnedUnit(21L)).thenReturn(new MoodleUnitStudyContext(
                21L, "Java Programming", "Introduction", "moodle.example.edu", 12L, "Unit 1: Introduction\narrays"));
        when(syllabusDocumentRepository
                .findByUserEmailAndSourceTypeAndMoodleSiteHostAndMoodleCourseIdOrderByFileNameAsc(
                        EMAIL, "MOODLE", "moodle.example.edu", 12L))
                .thenReturn(List.of());
        GeneratedNotePayload payload = new GeneratedNotePayload();
        when(noteGenerator.generate(eq("Java Programming"), eq("Introduction"), anyList(), anyString()))
                .thenReturn(payload);
        when(noteService.saveGeneratedNote(21L, payload)).thenReturn(new NoteResponse(
                8L, 21L, "Introduction notes", "Saved summary", List.of("A"), List.of("B"), List.of("C"),
                null, NoteSource.AI, null, null));

        SyllabusChatRequest request = new SyllabusChatRequest();
        request.setQuestion("Create notes on this unit");
        var response = service.askUnitQuestion(21L, request);

        assertTrue(response.getAnswer().contains("Saved notes for Introduction"));
        verify(noteService).saveGeneratedNote(21L, payload);
        verify(geminiEmbeddingClient, never()).embed(anyList());
        verify(syllabusAnswerGenerator, never()).answer(any(), anyList());
    }

    @Test
    void unitWorkspaceReturnsListedHeadingsWithoutNotes() {
        String syllabus = """
                Unit 1: Introduction
                arrays
                loops
                Unit 2: Collections
                lists
                """;
        when(contextStore.loadOwnedUnit(21L)).thenReturn(new MoodleUnitStudyContext(
                21L, "Java Programming", "Introduction", "moodle.example.edu", 12L, syllabus));
        when(moodleUnitFileService.list(21L)).thenReturn(List.of());

        var workspace = service.unitWorkspace(21L);

        assertEquals("Introduction", workspace.unitName());
        assertEquals(List.of("arrays", "loops"), workspace.listedTopics());
        verify(noteGenerator, never()).generate(any(), any(), anyList());
    }

    @Test
    void createNotesIntentMatchesCommonPhrases() {
        assertTrue(MoodleUnitStudyService.asksToCreateNotes("Create notes on this unit"));
        assertTrue(MoodleUnitStudyService.asksToCreateNotes("Please generate notes for the selected unit"));
        assertFalse(MoodleUnitStudyService.asksToCreateNotes("What is an array?"));
    }

    private SyllabusDocument document(String role, String fileName, Long topicId, String text) {
        SyllabusDocument document = new SyllabusDocument();
        document.setFileRole(role);
        document.setFileName(fileName);
        document.setMoodleTopicId(topicId);
        SyllabusPage page = new SyllabusPage();
        page.setPageNumber(1);
        page.setText(text);
        document.addPage(page);
        return document;
    }
}
