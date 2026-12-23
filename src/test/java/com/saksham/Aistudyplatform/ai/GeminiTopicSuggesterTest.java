package com.saksham.Aistudyplatform.ai;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.jsonPath;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withBadRequest;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withException;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServiceUnavailable;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withTooManyRequests;

import java.net.SocketTimeoutException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import com.saksham.Aistudyplatform.dto.SyllabusPageResponse;
import com.saksham.Aistudyplatform.exception.AiGenerationException;
import com.saksham.Aistudyplatform.exception.AiRateLimitException;
import com.saksham.Aistudyplatform.exception.AiTimeoutException;

import jakarta.validation.Validation;
import jakarta.validation.Validator;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

class GeminiTopicSuggesterTest {

    private static final String BASE_URL = "https://gemini.example.test";
    private static final String MODEL = "test-model";
    private static final String API_KEY = "test-api-key";
    private static final String GENERATION_URL = BASE_URL + "/v1beta/models/" + MODEL + ":generateContent";

    private final ObjectMapper objectMapper = new JsonMapper();
    private final Validator validator = Validation.buildDefaultValidatorFactory().getValidator();

    @Test
    void validResponseReturnsSuggestionsWithPageNumbers() throws Exception {
        TestContext context = testContext(0, API_KEY);
        context.server.expect(requestTo(GENERATION_URL))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("x-goog-api-key", API_KEY))
                .andExpect(jsonPath("$.generationConfig.responseSchema.type").value("ARRAY"))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("<subject>Java</subject>")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("<page number=\\\"2\\\">")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("syllabus-level topics")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("number of suggestions should normally match")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Choose only one primary hierarchy")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Ignore cover-page metadata")))
                .andRespond(withSuccess(geminiResponse(validSuggestions()), MediaType.APPLICATION_JSON));

        var suggestions = context.suggester.suggest("Java", pages());

        assertEquals(2, suggestions.size());
        assertEquals("Classes", suggestions.get(0).getTopic());
        assertEquals(List.of(1, 2), suggestions.get(0).getPageNumbers());
        context.server.verify();
    }

    @Test
    void serviceUnavailableThenSuccessRetries() throws Exception {
        TestContext context = testContext(1, API_KEY);
        context.server.expect(requestTo(GENERATION_URL)).andRespond(withServiceUnavailable());
        context.server.expect(requestTo(GENERATION_URL))
                .andRespond(withSuccess(geminiResponse(validSuggestions()), MediaType.APPLICATION_JSON));

        assertEquals(2, context.suggester.suggest("Java", pages()).size());
        context.server.verify();
    }

    @Test
    void malformedStructuredJsonThenSuccessRetries() throws Exception {
        TestContext context = testContext(1, API_KEY);
        context.server.expect(requestTo(GENERATION_URL))
                .andRespond(withSuccess(geminiResponse("{not-json"), MediaType.APPLICATION_JSON));
        context.server.expect(requestTo(GENERATION_URL))
                .andRespond(withSuccess(geminiResponse(validSuggestions()), MediaType.APPLICATION_JSON));

        assertEquals(2, context.suggester.suggest("Java", pages()).size());
        context.server.verify();
    }

    @Test
    void skipsInvalidSuggestionItemsAndKeepsValidOnes() throws Exception {
        TestContext context = testContext(0, API_KEY);
        context.server.expect(requestTo(GENERATION_URL))
                .andRespond(withSuccess(geminiResponse(mixedSuggestionsJson()), MediaType.APPLICATION_JSON));

        var suggestions = context.suggester.suggest("Java", pages());

        assertEquals(1, suggestions.size());
        assertEquals("Classes", suggestions.get(0).getTopic());
        context.server.verify();
    }

    @Test
    void emptyPageBatchIsSkippedAndDuplicateTopicsAreMergedAcrossBatches() throws Exception {
        TestContext context = testContext(0, API_KEY);
        context.server.expect(requestTo(GENERATION_URL))
                .andRespond(withSuccess(geminiResponse("[]"), MediaType.APPLICATION_JSON));
        context.server.expect(requestTo(GENERATION_URL))
                .andRespond(withSuccess(geminiResponse(
                        "[{\"topic\":\"Classes\",\"pageNumbers\":[4]}]"),
                        MediaType.APPLICATION_JSON));
        context.server.expect(requestTo(GENERATION_URL))
                .andRespond(withSuccess(geminiResponse(
                        "[{\"topic\":\"classes\",\"pageNumbers\":[8]},"
                                + "{\"topic\":\"Inheritance\",\"pageNumbers\":[9]}]"),
                        MediaType.APPLICATION_JSON));

        var suggestions = context.suggester.suggest("Java", List.of(
                new SyllabusPageResponse(1, "Cover"),
                new SyllabusPageResponse(2, "Overview"),
                new SyllabusPageResponse(3, "Objectives"),
                new SyllabusPageResponse(4, "Classes"),
                new SyllabusPageResponse(5, "Classes continued"),
                new SyllabusPageResponse(6, "Classes continued"),
                new SyllabusPageResponse(7, "More classes"),
                new SyllabusPageResponse(8, "Classes continued"),
                new SyllabusPageResponse(9, "Inheritance")));

        assertEquals(2, suggestions.size());
        assertEquals(List.of(4, 8), suggestions.get(0).getPageNumbers());
        assertEquals(List.of(9), suggestions.get(1).getPageNumbers());
        context.server.verify();
    }

    @Test
    void exhaustedRateLimitThrowsRateLimitException() {
        TestContext context = testContext(1, API_KEY);
        context.server.expect(requestTo(GENERATION_URL)).andRespond(withTooManyRequests());
        context.server.expect(requestTo(GENERATION_URL)).andRespond(withTooManyRequests());

        assertThrows(AiRateLimitException.class,
                () -> context.suggester.suggest("Java", pages()));
        context.server.verify();
    }

    @Test
    void badRequestFailsImmediatelyWithoutRetry() {
        TestContext context = testContext(2, API_KEY);
        context.server.expect(requestTo(GENERATION_URL)).andRespond(withBadRequest());

        assertThrows(AiGenerationException.class,
                () -> context.suggester.suggest("Java", pages()));
        context.server.verify();
    }

    @Test
    void timeoutThrowsTimeoutExceptionWithoutRetry() {
        TestContext context = testContext(2, API_KEY);
        context.server.expect(requestTo(GENERATION_URL))
                .andRespond(withException(new SocketTimeoutException("read timed out")));

        assertThrows(AiTimeoutException.class,
                () -> context.suggester.suggest("Java", pages()));
        context.server.verify();
    }

    @Test
    void malformedJsonMissingCandidatesAndAllInvalidSuggestionsFail() throws Exception {
        TestContext malformed = testContext(0, API_KEY);
        malformed.server.expect(requestTo(GENERATION_URL))
                .andRespond(withSuccess(geminiResponse("{not-json"), MediaType.APPLICATION_JSON));
        assertThrows(AiGenerationException.class,
                () -> malformed.suggester.suggest("Java", pages()));
        malformed.server.verify();

        TestContext missingCandidates = testContext(0, API_KEY);
        missingCandidates.server.expect(requestTo(GENERATION_URL))
                .andRespond(withSuccess("{}", MediaType.APPLICATION_JSON));
        assertThrows(AiGenerationException.class,
                () -> missingCandidates.suggester.suggest("Java", pages()));
        missingCandidates.server.verify();

        TestContext invalidSuggestion = testContext(0, API_KEY);
        invalidSuggestion.server.expect(requestTo(GENERATION_URL))
                .andRespond(withSuccess(geminiResponse("[{\"topic\":\"\",\"pageNumbers\":[]}]"),
                        MediaType.APPLICATION_JSON));
        assertThrows(AiGenerationException.class,
                () -> invalidSuggestion.suggester.suggest("Java", pages()));
        invalidSuggestion.server.verify();
    }

    @Test
    void sameBatchDuplicateTopicsAreMergedAndUnknownPageSuggestionsFail() throws Exception {
        TestContext duplicate = testContext(0, API_KEY);
        duplicate.server.expect(requestTo(GENERATION_URL))
                .andRespond(withSuccess(geminiResponse(
                        "[{\"topic\":\"Classes\",\"pageNumbers\":[1]},"
                                + "{\"topic\":\"classes\",\"pageNumbers\":[2]}]"),
                        MediaType.APPLICATION_JSON));
        var merged = duplicate.suggester.suggest("Java", pages());
        assertEquals(1, merged.size());
        assertEquals("Classes", merged.get(0).getTopic());
        assertEquals(List.of(1, 2), merged.get(0).getPageNumbers());
        duplicate.server.verify();

        TestContext unknownPage = testContext(0, API_KEY);
        unknownPage.server.expect(requestTo(GENERATION_URL))
                .andRespond(withSuccess(geminiResponse(
                        "[{\"topic\":\"Classes\",\"pageNumbers\":[3]}]"),
                        MediaType.APPLICATION_JSON));
        assertThrows(AiGenerationException.class,
                () -> unknownPage.suggester.suggest("Java", pages()));
        unknownPage.server.verify();
    }

    @Test
    void blankApiKeyFailsBeforeMakingHttpRequest() {
        TestContext context = testContext(1, " ");

        assertThrows(AiGenerationException.class,
                () -> context.suggester.suggest("Java", pages()));
        context.server.verify();
    }

    @Test
    void timeoutCauseFromRestClientExceptionFailsWithoutRetry() {
        AiProperties properties = properties(1, API_KEY);
        RestClient.Builder builder = RestClient.builder()
                .requestInterceptor((request, body, execution) -> {
                    throw new RestClientException("Read failed", new SocketTimeoutException("read timed out"));
                });
        GeminiTopicSuggester suggester = new GeminiTopicSuggester(
                properties, builder, objectMapper, validator);

        assertThrows(AiTimeoutException.class,
                () -> suggester.suggest("Java", pages()));
    }

    private TestContext testContext(int maxRetries, String apiKey) {
        AiProperties properties = properties(maxRetries, apiKey);
        RestClient.Builder builder = RestClient.builder();
        GeminiTopicSuggester suggester = new GeminiTopicSuggester(
                properties, builder, objectMapper, validator);
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        return new TestContext(suggester, server);
    }

    private AiProperties properties(int maxRetries, String apiKey) {
        AiProperties properties = new AiProperties();
        properties.setApiKey(apiKey);
        properties.setBaseUrl(BASE_URL);
        properties.setModel(MODEL);
        properties.setConnectTimeoutMs(1000);
        properties.setReadTimeoutMs(1000);
        properties.setMaxRetries(maxRetries);
        properties.setRetryDelayMs(0);
        properties.setMaxOutputTokens(512);
        properties.setThinkingLevel("minimal");
        return properties;
    }

    private List<SyllabusPageResponse> pages() {
        return List.of(
                new SyllabusPageResponse(1, "Classes and objects"),
                new SyllabusPageResponse(2, "Inheritance and polymorphism"));
    }

    private String validSuggestions() throws JacksonException {
        Map<String, Object> first = new LinkedHashMap<>();
        first.put("topic", "Classes");
        first.put("pageNumbers", List.of(1, 2));
        Map<String, Object> second = new LinkedHashMap<>();
        second.put("topic", "Inheritance");
        second.put("pageNumbers", List.of(2));
        return objectMapper.writeValueAsString(List.of(first, second));
    }

    private String mixedSuggestionsJson() throws JacksonException {
        Map<String, Object> valid = Map.of("topic", "Classes", "pageNumbers", List.of(1));
        Map<String, Object> blank = Map.of("topic", "   ", "pageNumbers", List.of(1));
        Map<String, Object> unknownPage = Map.of("topic", "Unknown page", "pageNumbers", List.of(99));
        Map<String, Object> tooLong = Map.of("topic", "x".repeat(201), "pageNumbers", List.of(2));
        return objectMapper.writeValueAsString(List.of(valid, blank, unknownPage, tooLong));
    }

    private String geminiResponse(String suggestionsJson) throws JacksonException {
        return "{\"candidates\":[{\"content\":{\"parts\":[{\"text\":"
                + objectMapper.writeValueAsString(suggestionsJson)
                + "}]}}]}";
    }

    private record TestContext(GeminiTopicSuggester suggester, MockRestServiceServer server) {
    }
}
