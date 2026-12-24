package com.saksham.Aistudyplatform;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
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
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.saksham.Aistudyplatform.repository.SyllabusChunkRepository;

@SpringBootTest
@Transactional
class SyllabusPersistenceFlowIntegrationTest {

    @Autowired
    private WebApplicationContext applicationContext;

    @Autowired
    private FilterChainProxy springSecurityFilterChain;

    @Autowired
    private SyllabusChunkRepository syllabusChunkRepository;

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
        return new MockMultipartFile(
                "file",
                "java.pdf",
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
