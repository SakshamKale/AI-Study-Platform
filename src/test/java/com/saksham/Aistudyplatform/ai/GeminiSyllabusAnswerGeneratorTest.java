package com.saksham.Aistudyplatform.ai;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.jsonPath;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withTooManyRequests;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import com.saksham.Aistudyplatform.entity.SyllabusChunk;
import com.saksham.Aistudyplatform.exception.AiGenerationException;

import jakarta.validation.Validation;
import org.springframework.test.util.ReflectionTestUtils;
import tools.jackson.databind.json.JsonMapper;

class GeminiSyllabusAnswerGeneratorTest {

    private static final String BASE_URL = "https://gemini.example.test";
    private static final String API_KEY = "test-api-key";
    private static final String URL = BASE_URL + "/v1beta/models/gemini-test:generateContent";
    private static final String GROK_URL = "https://xai.example.test/v1/chat/completions";

    @Test
    void sendsQuestionAndRetrievedEvidenceAndParsesPageCitations() {
        TestContext context = testContext();
        SyllabusChunk evidence = chunk(4, "A class defines fields and methods.");
        ReflectionTestUtils.setField(evidence, "id", 10L);
        var document = new com.saksham.Aistudyplatform.entity.SyllabusDocument();
        document.setFileName("java.pdf");
        evidence.setDocument(document);
        context.server.expect(requestTo(URL))
                .andExpect(header("x-goog-api-key", API_KEY))
                .andExpect(jsonPath("$.generationConfig.responseMimeType").value("application/json"))
                .andExpect(jsonPath("$.contents[0].parts[0].text").value(
                        org.hamcrest.Matchers.containsString("A class defines fields and methods.")))
                .andExpect(jsonPath("$.contents[0].parts[0].text").value(
                        org.hamcrest.Matchers.containsString("<passage id=\"10\" source=\"java.pdf\" page=\"4\">")))
                .andRespond(withSuccess(
                        "{\"candidates\":[{\"content\":{\"parts\":[{\"text\":\"{\\\"answer\\\":\\\"A class defines fields and methods.\\\",\\\"citedChunkIds\\\":[10]}\"}]}}]}",
                        MediaType.APPLICATION_JSON));

        var answer = context.generator.answer("What is a class?", List.of(evidence));

        assertEquals("A class defines fields and methods.", answer.getAnswer());
        assertEquals(List.of(10L), answer.getCitedChunkIds());
        context.server.verify();
    }

    @Test
    void fallsBackToGrokWhenGeminiIsRateLimited() {
        TestContext context = fallbackContext();
        SyllabusChunk evidence = chunk(4, "A class defines fields and methods.");
        ReflectionTestUtils.setField(evidence, "id", 10L);
        context.server.expect(requestTo(URL))
                .andRespond(withTooManyRequests());
        context.server.expect(requestTo(GROK_URL))
                .andExpect(header("Authorization", "Bearer xai-safe-key"))
                .andRespond(withSuccess(
                        "{\"choices\":[{\"message\":{\"content\":\"{\\\"answer\\\":\\\"A class defines fields and methods.\\\",\\\"citedChunkIds\\\":[10]}\"}}]}",
                        MediaType.APPLICATION_JSON));

        var answer = context.generator.answer("What is a class?", List.of(evidence));

        assertEquals("A class defines fields and methods.", answer.getAnswer());
        assertEquals(List.of(10L), answer.getCitedChunkIds());
        context.server.verify();
    }

    @Test
    void unitQuestionMixesSavedContextWithGeneratedAnswerAndFallsBackToGrok() {
        TestContext context = fallbackContext();
        SyllabusChunk evidence = chunk(4, "RAW_SYLLABUS_TOKEN arrays store items.");
        ReflectionTestUtils.setField(evidence, "id", 10L);
        var document = new com.saksham.Aistudyplatform.entity.SyllabusDocument();
        document.setFileName("syllabus.pdf");
        evidence.setDocument(document);
        context.server.expect(requestTo(URL))
                .andRespond(withTooManyRequests());
        context.server.expect(requestTo(GROK_URL))
                .andExpect(header("Authorization", "Bearer xai-safe-key"))
                .andExpect(jsonPath("$.messages[0].content").value(
                        org.hamcrest.Matchers.containsString("Do not answer from the retrieved or saved text alone")))
                .andExpect(jsonPath("$.messages[0].content").value(
                        org.hamcrest.Matchers.containsString("RAW_SYLLABUS_TOKEN")))
                .andExpect(jsonPath("$.messages[0].content").value(
                        org.hamcrest.Matchers.containsString("SAVED_NOTE_TOKEN")))
                .andExpect(jsonPath("$.messages[0].content").value(
                        org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString(
                                "Answer the learner using only the PDF evidence below"))))
                .andRespond(withSuccess(
                        "{\"choices\":[{\"message\":{\"content\":\"{\\\"answer\\\":\\\"A generated explanation of arrays.\\\",\\\"citedChunkIds\\\":[10]}\"}}]}",
                        MediaType.APPLICATION_JSON));

        var answer = context.generator.answerUnitQuestion(
                "What is an array?",
                "Java Programming",
                "Introduction",
                "SAVED_NOTE_TOKEN arrays have indexes.",
                List.of(evidence));

        assertEquals("A generated explanation of arrays.", answer.getAnswer());
        assertEquals(List.of(10L), answer.getCitedChunkIds());
        context.server.verify();
    }

    @Test
    void unitQuestionPromptTellsTheModelToGenerateNotCopyPassages() {
        TestContext context = testContext();
        context.server.expect(requestTo(URL))
                .andExpect(jsonPath("$.contents[0].parts[0].text").value(
                        org.hamcrest.Matchers.containsString("Mix that context with accurate subject knowledge")))
                .andExpect(jsonPath("$.contents[0].parts[0].text").value(
                        org.hamcrest.Matchers.containsString("Never say that the PDF does not provide enough information")))
                .andExpect(jsonPath("$.contents[0].parts[0].text").value(
                        org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString(
                                "If the evidence does not answer the question"))))
                .andRespond(withSuccess(
                        "{\"candidates\":[{\"content\":{\"parts\":[{\"text\":\"{\\\"answer\\\":\\\"Inheritance lets a class reuse behaviour.\\\",\\\"citedChunkIds\\\":[]}\"}]}}]}",
                        MediaType.APPLICATION_JSON));

        var answer = context.generator.answerUnitQuestion(
                "Explain inheritance", "Java", "Introduction", "", List.of());

        assertEquals("Inheritance lets a class reuse behaviour.", answer.getAnswer());
        context.server.verify();
    }

    @Test
    void rejectsMalformedStructuredAnswer() {
        TestContext context = testContext();
        context.server.expect(requestTo(URL))
                .andRespond(withSuccess(
                        "{\"candidates\":[{\"content\":{\"parts\":[{\"text\":\"not json\"}]}}]}",
                        MediaType.APPLICATION_JSON));

        assertThrows(AiGenerationException.class,
                () -> context.generator.answer("Question?", List.of(chunk(1, "Evidence"))));
        context.server.verify();
    }

    private TestContext testContext() {
        return testContext(false);
    }

    private TestContext fallbackContext() {
        return testContext(true);
    }

    private TestContext testContext(boolean grokFallback) {
        AiProperties properties = new AiProperties();
        properties.setApiKey(API_KEY);
        properties.setBaseUrl(BASE_URL);
        properties.setModel("gemini-test");
        properties.setConnectTimeoutMs(1000);
        properties.setReadTimeoutMs(1000);
        properties.setMaxRetries(0);
        properties.setRetryDelayMs(0);
        if (grokFallback) {
            properties.setXaiApiKey("xai-safe-key");
            properties.setXaiBaseUrl("https://xai.example.test/v1");
            properties.setXaiModel("grok-test");
        }
        RestClient.Builder builder = RestClient.builder();
        GeminiSyllabusAnswerGenerator generator = new GeminiSyllabusAnswerGenerator(
                properties, builder, new JsonMapper(), Validation.buildDefaultValidatorFactory().getValidator());
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        return new TestContext(generator, server);
    }

    private SyllabusChunk chunk(int page, String text) {
        SyllabusChunk chunk = new SyllabusChunk();
        chunk.setPageNumber(page);
        chunk.setText(text);
        return chunk;
    }

    private record TestContext(GeminiSyllabusAnswerGenerator generator, MockRestServiceServer server) {
    }
}
