package com.saksham.Aistudyplatform;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.List;
import java.util.UUID;

import org.springframework.data.domain.PageRequest;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.web.FilterChainProxy;
import org.springframework.test.context.transaction.TestTransaction;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.saksham.Aistudyplatform.repository.SyllabusChunkRepository;
import com.saksham.Aistudyplatform.ai.GeminiEmbeddingClient;
import com.saksham.Aistudyplatform.ai.SyllabusAnswerGenerator;
import com.saksham.Aistudyplatform.dto.GeneratedSyllabusAnswer;

@SpringBootTest
@Transactional
class SyllabusPersistenceFlowIntegrationTest {

    @Autowired
    private WebApplicationContext applicationContext;

    @Autowired
    private FilterChainProxy springSecurityFilterChain;

    @Autowired
    private SyllabusChunkRepository syllabusChunkRepository;

    @MockitoBean
    private GeminiEmbeddingClient geminiEmbeddingClient;

    @MockitoBean
    private SyllabusAnswerGenerator syllabusAnswerGenerator;

    private final ObjectMapper objectMapper = new ObjectMapper();
    private MockMvc mockMvc;

    @BeforeEach
    void setUpMockMvc() {
        mockMvc = MockMvcBuilders.webAppContextSetup(applicationContext)
                .addFilters(springSecurityFilterChain)
                .build();
    }

    @Test
    void ownerCanPersistAndReadSyllabusButAnotherUserCannotReadIt() throws Exception {
        String userAEmail = "syllabus-a-" + UUID.randomUUID() + "@example.com";
        String userBEmail = "syllabus-b-" + UUID.randomUUID() + "@example.com";
        String password = "test-password-123";

        register(userAEmail, password);
        String userAToken = login(userAEmail, password);

        MvcResult createResult = mockMvc.perform(
                        multipart("/api/syllabi")
                                .file(pdfFile())
                                .header("Authorization", "Bearer " + userAToken))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.pageCount").value(2))
                .andExpect(jsonPath("$.pages[0].pageNumber").value(1))
                .andExpect(jsonPath("$.pages[1].pageNumber").value(2))
                .andReturn();

        JsonNode created = objectMapper.readTree(createResult.getResponse().getContentAsString());
        long documentId = created.path("id").asLong();
        var savedChunks = syllabusChunkRepository
                .findByDocument_IdAndDocument_User_EmailOrderByPageNumberAscChunkIndexAsc(documentId, userAEmail);
        org.junit.jupiter.api.Assertions.assertEquals(2, savedChunks.size());
        org.junit.jupiter.api.Assertions.assertEquals(1, savedChunks.get(0).getPageNumber());
        org.junit.jupiter.api.Assertions.assertEquals(2, savedChunks.get(1).getPageNumber());

        savedChunks.get(0).setEmbedding(vectorWith(0));
        savedChunks.get(1).setEmbedding(vectorWith(1));
        syllabusChunkRepository.saveAll(savedChunks);
        var nearestChunks = syllabusChunkRepository.findNearestForOwner(
                documentId, userAEmail, vectorWith(0), PageRequest.of(0, 2));
        org.junit.jupiter.api.Assertions.assertEquals(1, nearestChunks.get(0).getPageNumber());
        org.junit.jupiter.api.Assertions.assertEquals(2, nearestChunks.get(1).getPageNumber());
        org.junit.jupiter.api.Assertions.assertArrayEquals(vectorWith(0), nearestChunks.get(0).getEmbedding());

        mockMvc.perform(get("/api/syllabi/{id}", documentId)
                        .header("Authorization", "Bearer " + userAToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fileName").value("java.pdf"))
                .andExpect(jsonPath("$.pages[0].text").value(org.hamcrest.Matchers.containsString("Classes")));

        register(userBEmail, password);
        String userBToken = login(userBEmail, password);

        mockMvc.perform(get("/api/syllabi/{id}", documentId)
                        .header("Authorization", "Bearer " + userBToken))
                .andExpect(status().isNotFound());

        TestTransaction.flagForRollback();
    }

    @Test
    void ownerCanAskAcrossSavedPdfsAndAnotherUserGetsNoOtherUsersPdfContent() throws Exception {
        String userAEmail = "chat-a-" + UUID.randomUUID() + "@example.com";
        String userBEmail = "chat-b-" + UUID.randomUUID() + "@example.com";
        String password = "test-password-123";
        register(userAEmail, password);
        String userAToken = login(userAEmail, password);
        register(userBEmail, password);
        String userBToken = login(userBEmail, password);

        MvcResult createResult = mockMvc.perform(multipart("/api/syllabi")
                        .file(pdfFile())
                        .header("Authorization", "Bearer " + userAToken))
                .andExpect(status().isCreated())
                .andReturn();
        long documentId = objectMapper.readTree(createResult.getResponse().getContentAsString())
                .path("id").asLong();

        MvcResult secondCreateResult = mockMvc.perform(multipart("/api/syllabi")
                        .file(pdfFile("algorithms.pdf"))
                        .header("Authorization", "Bearer " + userAToken))
                .andExpect(status().isCreated())
                .andReturn();
        long secondDocumentId = objectMapper.readTree(secondCreateResult.getResponse().getContentAsString())
                .path("id").asLong();

        var chunks = syllabusChunkRepository
                .findByDocument_IdAndDocument_User_EmailOrderByPageNumberAscChunkIndexAsc(documentId, userAEmail);
        chunks.forEach(chunk -> chunk.setEmbedding(vectorWith(0)));
        syllabusChunkRepository.saveAll(chunks);
        var secondDocumentChunks = syllabusChunkRepository
                .findByDocument_IdAndDocument_User_EmailOrderByPageNumberAscChunkIndexAsc(secondDocumentId, userAEmail);
        secondDocumentChunks.forEach(chunk -> chunk.setEmbedding(vectorWith(0)));
        syllabusChunkRepository.saveAll(secondDocumentChunks);

        GeneratedSyllabusAnswer generated = new GeneratedSyllabusAnswer();
        generated.setAnswer("The PDF describes classes and objects.");
        generated.setCitedChunkIds(List.of(secondDocumentChunks.get(0).getId()));
        when(geminiEmbeddingClient.embed(List.of("What does this PDF explain?")))
                .thenReturn(List.of(vectorWith(0)));
        when(syllabusAnswerGenerator.answer(anyString(), anyList())).thenReturn(generated);

        mockMvc.perform(post("/api/syllabi/chat")
                        .header("Authorization", "Bearer " + userAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"question\":\"What does this PDF explain?\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.answer").value("The PDF describes classes and objects."))
                .andExpect(jsonPath("$.citations[0].fileName").value("algorithms.pdf"))
                .andExpect(jsonPath("$.citations[0].pageNumber").value(1));

        clearInvocations(syllabusAnswerGenerator);
        mockMvc.perform(post("/api/syllabi/chat")
                        .header("Authorization", "Bearer " + userBToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"question\":\"What does this PDF explain?\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.citations.length()").value(0))
                .andExpect(jsonPath("$.answer").value(
                        "Upload a PDF before asking questions about your study materials."));
        verify(syllabusAnswerGenerator, never()).answer(anyString(), anyList());

        TestTransaction.flagForRollback();
    }

    private void register(String email, String password) throws Exception {
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Integration Test\",\"email\":\""
                                + email + "\",\"password\":\"" + password + "\"}"))
                .andExpect(status().isCreated());
    }

    private String login(String email, String password) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"password\":\""
                                + password + "\"}"))
                .andExpect(status().isOk())
                .andReturn();

        return objectMapper.readTree(result.getResponse().getContentAsString())
                .path("token")
                .asText();
    }

    private float[] vectorWith(int activeIndex) {
        float[] vector = new float[768];
        vector[activeIndex] = 1.0f;
        return vector;
    }

    private MockMultipartFile pdfFile() throws IOException {
        return pdfFile("java.pdf");
    }

    private MockMultipartFile pdfFile(String fileName) throws IOException {
        return new MockMultipartFile(
                "file",
                fileName,
                "application/pdf",
                createPdfBytes());
    }

    private byte[] createPdfBytes() throws IOException {
        try (PDDocument document = new PDDocument();
                ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            PDType1Font font = new PDType1Font(Standard14Fonts.FontName.HELVETICA);

            addPage(document, font, "Classes and objects in Java programming");
            addPage(document, font, "Inheritance and polymorphism in Java");

            document.save(output);
            return output.toByteArray();
        }
    }

    private void addPage(PDDocument document, PDType1Font font, String text) throws IOException {
        PDPage page = new PDPage();
        document.addPage(page);
        try (PDPageContentStream content = new PDPageContentStream(document, page)) {
            content.beginText();
            content.setFont(font, 12);
            content.newLineAtOffset(72, 720);
            content.showText(text);
            content.endText();
        }
    }
}
