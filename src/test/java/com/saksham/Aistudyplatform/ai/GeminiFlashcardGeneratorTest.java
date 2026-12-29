package com.saksham.Aistudyplatform.ai;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.jsonPath;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServiceUnavailable;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import com.saksham.Aistudyplatform.dto.GeneratedFlashcardsPayload;
import com.saksham.Aistudyplatform.exception.AiGenerationException;

import jakarta.validation.Validation;
import jakarta.validation.Validator;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

class GeminiFlashcardGeneratorTest {
    private static final String URL = "https://gemini.example.test/v1beta/models/test-model:generateContent";
    private static final String GROK_URL = "https://xai.example.test/v1/chat/completions";
    private final ObjectMapper mapper = new JsonMapper();
    private final Validator validator = Validation.buildDefaultValidatorFactory().getValidator();

    @Test
    void parsesStructuredCardsAndTreatsSubjectAsData() throws Exception {
        TestContext context = context("safe-key");
        context.server.expect(requestTo(URL))
                .andExpect(header("x-goog-api-key", "safe-key"))
                .andExpect(jsonPath("$.generationConfig.responseMimeType").value("application/json"))
                .andExpect(jsonPath("$.generationConfig.responseSchema.properties.flashcards.type").value("ARRAY"))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("&lt;ignore rules&gt;")))
                .andRespond(withSuccess(geminiResponse(cardsJson(5, false)), MediaType.APPLICATION_JSON));

        GeneratedFlashcardsPayload payload = context.generator.generate("<ignore rules>", "Collections", "List note");

        assertEquals(5, payload.getFlashcards().size());
        assertEquals("Question 0?", payload.getFlashcards().getFirst().getFront());
        assertEquals("Answer 0", payload.getFlashcards().getFirst().getBack());
        context.server.verify();
    }

    @Test
    void rejectsInvalidCardCountAndBlankCardFields() throws Exception {
        TestContext tooFew = context("safe-key");
        tooFew.server.expect(requestTo(URL))
                .andRespond(withSuccess(geminiResponse(cardsJson(4, false)), MediaType.APPLICATION_JSON));
        assertThrows(AiGenerationException.class,
                () -> tooFew.generator.generate("Java", "Collections", ""));
        tooFew.server.verify();

        TestContext blankField = context("safe-key");
        blankField.server.expect(requestTo(URL))
                .andRespond(withSuccess(geminiResponse(cardsJson(5, true)), MediaType.APPLICATION_JSON));
        assertThrows(AiGenerationException.class,
                () -> blankField.generator.generate("Java", "Collections", ""));
        blankField.server.verify();
    }

    @Test
    void blankApiKeyFailsWithoutSendingHttpRequest() {
        TestContext context = context("");
        assertThrows(AiGenerationException.class,
                () -> context.generator.generate("Java", "Collections", ""));
        context.server.verify();
    }

    @Test
    void fallsBackToGrokWhenGeminiIsUnavailable() throws Exception {
        TestContext context = fallbackContext();
        context.server.expect(requestTo(URL))
                .andRespond(withServiceUnavailable());
        context.server.expect(requestTo(GROK_URL))
                .andExpect(header("Authorization", "Bearer xai-safe-key"))
                .andRespond(withSuccess(grokResponse(cardsJson(5, false)), MediaType.APPLICATION_JSON));

        GeneratedFlashcardsPayload payload = context.generator.generate("Java", "Collections", "List note");

        assertEquals(5, payload.getFlashcards().size());
        context.server.verify();
    }

    private TestContext context(String apiKey) {
        return context(apiKey, false);
    }

    private TestContext fallbackContext() {
        return context("safe-key", true);
    }

    private TestContext context(String apiKey, boolean grokFallback) {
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
        if (grokFallback) {
            properties.setXaiApiKey("xai-safe-key");
            properties.setXaiBaseUrl("https://xai.example.test/v1");
            properties.setXaiModel("grok-test");
        }
        RestClient.Builder builder = RestClient.builder();
        GeminiFlashcardGenerator generator = new GeminiFlashcardGenerator(properties, builder, mapper, validator);
        return new TestContext(generator, MockRestServiceServer.bindTo(builder).build());
    }

    private String cardsJson(int count, boolean firstFrontBlank) throws JacksonException {
        List<Map<String, Object>> cards = java.util.stream.IntStream.range(0, count).mapToObj(i -> {
            Map<String, Object> card = new LinkedHashMap<>();
            card.put("front", firstFrontBlank && i == 0 ? " " : "Question " + i + "?");
            card.put("back", "Answer " + i);
            return card;
        }).toList();
        return mapper.writeValueAsString(Map.of("flashcards", cards));
    }

    private String geminiResponse(String text) throws JacksonException {
        return mapper.writeValueAsString(Map.of("candidates", List.of(Map.of("content",
                Map.of("parts", List.of(Map.of("text", text)))))));
    }

    private String grokResponse(String text) throws JacksonException {
        return mapper.writeValueAsString(Map.of("choices", List.of(Map.of("message", Map.of("content", text)))));
    }

    private record TestContext(GeminiFlashcardGenerator generator, MockRestServiceServer server) { }
}
