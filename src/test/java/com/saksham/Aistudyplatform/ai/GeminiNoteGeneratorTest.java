package com.saksham.Aistudyplatform.ai;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.jsonPath;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withBadRequest;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withException;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServiceUnavailable;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withTooManyRequests;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withUnauthorizedRequest;

import java.net.SocketTimeoutException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import com.saksham.Aistudyplatform.dto.GeneratedNotePayload;
import com.saksham.Aistudyplatform.exception.AiGenerationException;
import com.saksham.Aistudyplatform.exception.AiRateLimitException;
import com.saksham.Aistudyplatform.exception.AiTimeoutException;

import jakarta.validation.Validation;
import jakarta.validation.Validator;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

class GeminiNoteGeneratorTest {

    private static final String BASE_URL = "https://gemini.example.test";
    private static final String MODEL = "test-model";
    private static final String API_KEY = "test-api-key";
    private static final String GENERATION_URL = BASE_URL + "/v1beta/models/" + MODEL + ":generateContent";

    private final ObjectMapper objectMapper = new JsonMapper();
    private final Validator validator = Validation.buildDefaultValidatorFactory().getValidator();

    @Test
    void validGeminiResponseWithDiagramReturnsPayload() throws Exception {
        TestContext context = testContext(2, API_KEY);
        context.server.expect(requestTo(GENERATION_URL))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("x-goog-api-key", API_KEY))
                .andExpect(jsonPath("$.generationConfig.thinkingConfig.thinkingBudget").value(0))
                .andRespond(withSuccess(geminiResponse(validPayload("flowchart TD\nA --> B")), MediaType.APPLICATION_JSON));

        GeneratedNotePayload payload = context.generator.generate("Computer Science", "Algorithms");

        assertEquals("Algorithms", payload.getTitle());
        assertEquals("flowchart TD\nA --> B", payload.getDiagram());
        context.server.verify();
    }

    @Test
    void nullAndBlankDiagramsNormalizeToNull() throws Exception {
        TestContext nullDiagram = testContext(0, API_KEY);
        nullDiagram.server.expect(requestTo(GENERATION_URL))
                .andRespond(withSuccess(geminiResponse(validPayload(null)), MediaType.APPLICATION_JSON));

        assertNull(nullDiagram.generator.generate("Math", "Sets").getDiagram());
        nullDiagram.server.verify();

        TestContext blankDiagram = testContext(0, API_KEY);
        blankDiagram.server.expect(requestTo(GENERATION_URL))
                .andRespond(withSuccess(geminiResponse(validPayload("   ")), MediaType.APPLICATION_JSON));

        assertNull(blankDiagram.generator.generate("Math", "Sets").getDiagram());
        blankDiagram.server.verify();
    }

    @Test
    void literalNullDiagramNormalizesToNull() throws Exception {
        TestContext context = testContext(0, API_KEY);
        context.server.expect(requestTo(GENERATION_URL))
                .andRespond(withSuccess(geminiResponse(validPayload("null")), MediaType.APPLICATION_JSON));

        assertNull(context.generator.generate("Math", "Sets").getDiagram());
        context.server.verify();
    }

    @Test
    void serviceUnavailableThenSuccessRetriesAndReturnsPayload() throws Exception {
        TestContext context = testContext(2, API_KEY);
        context.server.expect(requestTo(GENERATION_URL)).andRespond(withServiceUnavailable());
        context.server.expect(requestTo(GENERATION_URL))
                .andRespond(withSuccess(geminiResponse(validPayload(null)), MediaType.APPLICATION_JSON));

        GeneratedNotePayload payload = context.generator.generate("Java", "Collections");

        assertEquals("Algorithms", payload.getTitle());
        context.server.verify();
    }

    @Test
    void exhaustedServiceUnavailableThrowsGenerationException() {
        TestContext context = testContext(2, API_KEY);
        context.server.expect(requestTo(GENERATION_URL)).andRespond(withServiceUnavailable());
        context.server.expect(requestTo(GENERATION_URL)).andRespond(withServiceUnavailable());
        context.server.expect(requestTo(GENERATION_URL)).andRespond(withServiceUnavailable());

        assertThrows(AiGenerationException.class,
                () -> context.generator.generate("Java", "Collections"));
        context.server.verify();
    }

    @Test
    void exhaustedRateLimitThrowsRateLimitException() {
        TestContext context = testContext(2, API_KEY);
        context.server.expect(requestTo(GENERATION_URL)).andRespond(withTooManyRequests());
        context.server.expect(requestTo(GENERATION_URL)).andRespond(withTooManyRequests());
        context.server.expect(requestTo(GENERATION_URL)).andRespond(withTooManyRequests());

        assertThrows(AiRateLimitException.class,
                () -> context.generator.generate("Java", "Collections"));
        context.server.verify();
    }

    @Test
    void unauthorizedFailsImmediatelyWithoutRetry() {
        TestContext context = testContext(2, API_KEY);
        context.server.expect(requestTo(GENERATION_URL)).andRespond(withUnauthorizedRequest());

        assertThrows(AiGenerationException.class,
                () -> context.generator.generate("Java", "Collections"));
        context.server.verify();
    }

    @Test
    void badRequestFailsImmediatelyWithoutRetry() {
        TestContext context = testContext(2, API_KEY);
        context.server.expect(requestTo(GENERATION_URL)).andRespond(withBadRequest());

        assertThrows(AiGenerationException.class,
                () -> context.generator.generate("Java", "Collections"));
        context.server.verify();
    }

    @Test
    void timeoutFailsImmediatelyWithoutRetryAndThrowsTimeoutException() {
        TestContext context = testContext(2, API_KEY);
        context.server.expect(requestTo(GENERATION_URL))
                .andRespond(withException(new SocketTimeoutException("read timed out")));

        assertThrows(AiTimeoutException.class,
                () -> context.generator.generate("Java", "Collections"));
        context.server.verify();
    }

    @Test
    void restClientExceptionWithTimeoutCauseFailsWithoutRetryAndThrowsTimeoutException() {
        AiProperties properties = new AiProperties();
        properties.setApiKey(API_KEY);
        properties.setBaseUrl(BASE_URL);
        properties.setModel(MODEL);
        properties.setConnectTimeoutMs(1000);
        properties.setReadTimeoutMs(1000);
        properties.setMaxRetries(1);
        properties.setRetryDelayMs(0);
        properties.setMaxOutputTokens(512);
        properties.setThinkingBudget(0);

        AtomicInteger attempts = new AtomicInteger();
        RestClient.Builder builder = RestClient.builder()
                .requestInterceptor((request, body, execution) -> {
                    attempts.incrementAndGet();
                    throw new RestClientException("Read failed", new SocketTimeoutException("read timed out"));
                });

        GeminiNoteGenerator generator = new GeminiNoteGenerator(
                properties, builder, objectMapper, validator);

        assertThrows(AiTimeoutException.class,
                () -> generator.generate("Java", "Collections"));
        assertEquals(1, attempts.get());
    }

    @Test
    void thinkingLevelIsSentInsteadOfThinkingBudgetWhenConfigured() throws Exception {
        AiProperties properties = new AiProperties();
        properties.setApiKey(API_KEY);
        properties.setBaseUrl(BASE_URL);
        properties.setModel(MODEL);
        properties.setConnectTimeoutMs(1000);
        properties.setReadTimeoutMs(1000);
        properties.setMaxRetries(0);
        properties.setRetryDelayMs(0);
        properties.setMaxOutputTokens(512);
        properties.setThinkingBudget(0);
        properties.setThinkingLevel("minimal");

        RestClient.Builder builder = RestClient.builder();
        GeminiNoteGenerator generator = new GeminiNoteGenerator(
                properties, builder, objectMapper, validator);
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        server.expect(requestTo(GENERATION_URL))
                .andExpect(jsonPath("$.generationConfig.thinkingConfig.thinkingLevel").value("minimal"))
                .andExpect(jsonPath("$.generationConfig.thinkingConfig.thinkingBudget").doesNotExist())
                .andRespond(withSuccess(geminiResponse(validPayload(null)), MediaType.APPLICATION_JSON));

        generator.generate("Java", "Collections");
        server.verify();
    }

    @Test
    void malformedJsonAndMissingCandidatesThrowGenerationException() throws Exception {
        TestContext malformed = testContext(0, API_KEY);
        malformed.server.expect(requestTo(GENERATION_URL))
                .andRespond(withSuccess("{\"candidates\":[{\"content\":{\"parts\":[{\"text\":\"{not json\"}]}}]}",
                        MediaType.APPLICATION_JSON));

        assertThrows(AiGenerationException.class,
                () -> malformed.generator.generate("Java", "Collections"));
        malformed.server.verify();

        TestContext missingCandidate = testContext(0, API_KEY);
        missingCandidate.server.expect(requestTo(GENERATION_URL))
                .andRespond(withSuccess("{}", MediaType.APPLICATION_JSON));

        assertThrows(AiGenerationException.class,
                () -> missingCandidate.generator.generate("Java", "Collections"));
        missingCandidate.server.verify();
    }

    @Test
    void beanValidationFailureThrowsGenerationException() throws Exception {
        String invalidPayload = "{\"title\":\"Title\",\"summary\":\"\",\"keyConcepts\":[],"
                + "\"examples\":[\"Example\"],\"practiceQuestions\":[\"Question\"]}";
        TestContext context = testContext(0, API_KEY);
        context.server.expect(requestTo(GENERATION_URL))
                .andRespond(withSuccess(geminiResponse(invalidPayload), MediaType.APPLICATION_JSON));

        assertThrows(AiGenerationException.class,
                () -> context.generator.generate("Java", "Collections"));
        context.server.verify();
    }

    @Test
    void unitNotePromptIncludesListedTopicsAndNotAFileBody() throws Exception {
        TestContext context = testContext(0, API_KEY);
        context.server.expect(requestTo(GENERATION_URL))
                .andExpect(jsonPath("$.contents[0].parts[0].text").value(org.hamcrest.Matchers.containsString("arrays")))
                .andExpect(jsonPath("$.contents[0].parts[0].text").value(org.hamcrest.Matchers.containsString("<syllabusTopics>")))
                .andExpect(jsonPath("$.contents[0].parts[0].text").value(
                        org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString("FULL SYLLABUS FILE BODY"))))
                .andRespond(withSuccess(geminiResponse(validPayload(null)), MediaType.APPLICATION_JSON));

        context.generator.generate("Java Programming", "Introduction", List.of("arrays", "loops"));
        context.server.verify();
    }

    @Test
    void unitNotePromptUsesStudyContentAsContextAndDoesNotRefuse() throws Exception {
        TestContext context = testContext(0, API_KEY);
        context.server.expect(requestTo(GENERATION_URL))
                .andExpect(jsonPath("$.contents[0].parts[0].text").value(
                        org.hamcrest.Matchers.containsString("section in depth")))
                .andExpect(jsonPath("$.contents[0].parts[0].text").value(
                        org.hamcrest.Matchers.containsString("not the only source")))
                .andExpect(jsonPath("$.contents[0].parts[0].text").value(
                        org.hamcrest.Matchers.containsString(
                                "Never say the PDF does not provide enough information")))
                .andExpect(jsonPath("$.contents[0].parts[0].text").value(
                        org.hamcrest.Matchers.containsString("SHORT_SYLLABUS_TOKEN")))
                .andRespond(withSuccess(geminiResponse(validPayload(null)), MediaType.APPLICATION_JSON));

        context.generator.generate(
                "Java Programming",
                "Introduction",
                List.of("arrays", "loops"),
                "SHORT_SYLLABUS_TOKEN Unit 1 Introduction");
        context.server.verify();
    }

    @Test
    void fallsBackToGrokWhenGeminiIsRateLimited() throws Exception {
        TestContext context = testContext(0, API_KEY);
        context.properties.setXaiApiKey("xai-safe-key");
        context.properties.setXaiBaseUrl("https://xai.example.test/v1");
        context.properties.setXaiModel("grok-test");
        context.server.expect(requestTo(GENERATION_URL))
                .andRespond(withTooManyRequests());
        context.server.expect(requestTo("https://xai.example.test/v1/chat/completions"))
                .andExpect(header("Authorization", "Bearer xai-safe-key"))
                .andRespond(withSuccess(
                        objectMapper.writeValueAsString(Map.of(
                                "choices", List.of(Map.of("message", Map.of("content", validPayload(null)))))),
                        MediaType.APPLICATION_JSON));

        GeneratedNotePayload payload = context.generator.generate("Java", "Collections");

        assertEquals("Algorithms", payload.getTitle());
        context.server.verify();
    }

    @Test
    void blankApiKeyFailsBeforeMakingHttpRequest() {
        TestContext context = testContext(2, "  ");

        assertThrows(AiGenerationException.class,
                () -> context.generator.generate("Java", "Collections"));
        context.server.verify();
    }

    private TestContext testContext(int maxRetries, String apiKey) {
        AiProperties properties = new AiProperties();
        properties.setApiKey(apiKey);
        properties.setBaseUrl(BASE_URL);
        properties.setModel(MODEL);
        properties.setConnectTimeoutMs(1000);
        properties.setReadTimeoutMs(1000);
        properties.setMaxRetries(maxRetries);
        properties.setRetryDelayMs(0);
        properties.setMaxOutputTokens(512);
        properties.setThinkingBudget(0);

        RestClient.Builder builder = RestClient.builder();
        GeminiNoteGenerator generator = new GeminiNoteGenerator(
                properties, builder, objectMapper, validator);
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        return new TestContext(generator, server, properties);
    }

    private String validPayload(String diagram) throws JacksonException {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("title", "Algorithms");
        payload.put("summary", "Algorithms solve problems through defined steps.");
        payload.put("keyConcepts", List.of("Complexity", "Correctness", "Efficiency", "Data structures"));
        payload.put("examples", List.of("Binary search", "Merge sort"));
        payload.put("practiceQuestions", List.of("What is Big O?", "When is binary search useful?", "Compare sorting algorithms."));
        payload.put("diagram", diagram);
        return objectMapper.writeValueAsString(payload);
    }

    private String geminiResponse(String noteJson) throws JacksonException {
        return "{\"candidates\":[{\"content\":{\"parts\":[{\"text\":"
                + objectMapper.writeValueAsString(noteJson)
                + "}]}}]}";
    }

    private record TestContext(
            GeminiNoteGenerator generator,
            MockRestServiceServer server,
            AiProperties properties) {
    }
}
