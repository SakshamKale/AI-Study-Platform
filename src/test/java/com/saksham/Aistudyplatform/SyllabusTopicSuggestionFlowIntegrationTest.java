package com.saksham.Aistudyplatform;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.List;
import java.util.UUID;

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
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.transaction.TestTransaction;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.saksham.Aistudyplatform.ai.TopicSuggester;
import com.saksham.Aistudyplatform.dto.SyllabusTopicSuggestion;

@SpringBootTest
@Transactional
class SyllabusTopicSuggestionFlowIntegrationTest {

    @Autowired
    private WebApplicationContext applicationContext;

    @Autowired
    private FilterChainProxy springSecurityFilterChain;

    @MockitoBean
    private TopicSuggester topicSuggester;

    private final ObjectMapper objectMapper = new ObjectMapper();
    private MockMvc mockMvc;

    @BeforeEach
    void setUpMockMvc() {
        mockMvc = MockMvcBuilders.webAppContextSetup(applicationContext)
                .addFilters(springSecurityFilterChain)
                .build();
    }

    @Test
    void ownerCanRequestSuggestionsButAnotherUserCannot() throws Exception {
        String userAEmail = "suggestion-a-" + UUID.randomUUID() + "@example.com";
        String userBEmail = "suggestion-b-" + UUID.randomUUID() + "@example.com";
        String password = "test-password-123";

        register(userAEmail, password);
        String userAToken = login(userAEmail, password);
        long documentId = createSyllabus(userAToken);

        when(topicSuggester.suggest(eq("Java"), any()))
                .thenReturn(List.of(new SyllabusTopicSuggestion("Inheritance", List.of(2))));

        mockMvc.perform(post("/api/syllabi/{id}/suggest-topics", documentId)
                        .header("Authorization", "Bearer " + userAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"subject\":\"Java\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.documentId").value(documentId))
                .andExpect(jsonPath("$.subject").value("Java"))
                .andExpect(jsonPath("$.suggestions[0].topic").value("Inheritance"))
                .andExpect(jsonPath("$.suggestions[0].pageNumbers[0]").value(2));

        register(userBEmail, password);
        String userBToken = login(userBEmail, password);
        clearInvocations(topicSuggester);

        mockMvc.perform(post("/api/syllabi/{id}/suggest-topics", documentId)
                        .header("Authorization", "Bearer " + userBToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"subject\":\"Java\"}"))
                .andExpect(status().isNotFound());

        verify(topicSuggester, never()).suggest(any(), any());
        TestTransaction.flagForRollback();
    }

    private long createSyllabus(String token) throws Exception {
        MvcResult result = mockMvc.perform(
                        multipart("/api/syllabi")
                                .file(pdfFile())
                                .header("Authorization", "Bearer " + token))
                .andExpect(status().isCreated())
                .andReturn();
        JsonNode document = objectMapper.readTree(result.getResponse().getContentAsString());
        return document.path("id").asLong();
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
            addPage(document, font, "Classes");
            addPage(document, font, "Inheritance");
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
