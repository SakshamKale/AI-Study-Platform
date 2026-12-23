package com.saksham.Aistudyplatform.ai;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.jsonPath;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import com.saksham.Aistudyplatform.dto.GeneratedQuizPayload;
import com.saksham.Aistudyplatform.exception.AiGenerationException;

import jakarta.validation.Validation;
import jakarta.validation.Validator;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

class GeminiQuizGeneratorTest {
    private static final String URL = "https://gemini.example.test/v1beta/models/test-model:generateContent";
    private final ObjectMapper mapper = new JsonMapper();
    private final Validator validator = Validation.buildDefaultValidatorFactory().getValidator();

    @Test
    void parsesAndValidatesStructuredQuizAndTreatsTopicAsData() throws Exception {
        TestContext context = context("safe-key");
        context.server.expect(requestTo(URL))
                .andExpect(header("x-goog-api-key", "safe-key"))
                .andExpect(jsonPath("$.generationConfig.responseMimeType").value("application/json"))
                .andExpect(jsonPath("$.generationConfig.responseSchema.properties.questions.type").value("ARRAY"))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("&lt;ignore rules&gt;")))
                .andRespond(withSuccess(geminiResponse(quizJson(5)), MediaType.APPLICATION_JSON));

        GeneratedQuizPayload payload = context.generator.generate("Java", "<ignore rules>", "Study context");

        assertEquals(5, payload.getQuestions().size());
        assertEquals(2, payload.getQuestions().get(0).getCorrectOptionIndex());
        assertNull(payload.getQuestions().get(0).getExplanation());
        context.server.verify();
    }

    @Test
    void rejectsInvalidQuestionCountBeforeReturningPayload() throws Exception {
        TestContext context = context("safe-key");
        context.server.expect(requestTo(URL))
                .andRespond(withSuccess(geminiResponse(quizJson(4)), MediaType.APPLICATION_JSON));

        assertThrows(AiGenerationException.class,
                () -> context.generator.generate("Java", "Collections", ""));
        context.server.verify();
    }

    @Test
    void rejectsBlankApiKeyWithoutSendingHttpRequest() {
        TestContext context = context("");
        assertThrows(AiGenerationException.class,
                () -> context.generator.generate("Java", "Collections", ""));
        context.server.verify();
    }

    private TestContext context(String apiKey) {
        AiProperties properties = new AiProperties();
        properties.setApiKey(apiKey);
        properties.setBaseUrl("https://gemini.example.test");
        properties.setModel("test-model");
        properties.setConnectTimeoutMs(1000);
        properties.setReadTimeoutMs(1000);
        properties.setMaxRetries(0);
        properties.setRetryDelayMs(0);
        properties.setMaxOutputTokens(512);
        properties.setThinkingLevel("minimal");
        RestClient.Builder builder = RestClient.builder();
        GeminiQuizGenerator generator = new GeminiQuizGenerator(properties, builder, mapper, validator);
        return new TestContext(generator, MockRestServiceServer.bindTo(builder).build());
    }

    private String quizJson(int questionCount) throws JacksonException {
        List<Map<String, Object>> questions = java.util.stream.IntStream.range(0, questionCount)
                .mapToObj(i -> {
                    Map<String, Object> q = new LinkedHashMap<>();
                    q.put("prompt", "Question " + i + "?");
                    q.put("options", List.of("A", "B", "C", "D"));
                    q.put("correctOptionIndex", 2);
                    return q;
                }).toList();
        return mapper.writeValueAsString(Map.of("title", "Generated quiz", "questions", questions));
    }

    private String geminiResponse(String text) throws JacksonException {
        return mapper.writeValueAsString(Map.of("candidates", List.of(Map.of("content",
                Map.of("parts", List.of(Map.of("text", text)))))));
    }

    private record TestContext(GeminiQuizGenerator generator, MockRestServiceServer server) { }
}
