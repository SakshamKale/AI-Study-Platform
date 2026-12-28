package com.saksham.Aistudyplatform.ai;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import com.saksham.Aistudyplatform.dto.GeneratedPlannerInputPayload;
import com.saksham.Aistudyplatform.dto.StudyTopicContext;
import com.saksham.Aistudyplatform.exception.AiGenerationException;

import jakarta.validation.Validation;
import jakarta.validation.Validator;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

class GeminiPlannerInputExtractorTest {

    private static final String URL = "https://gemini.example.test/v1beta/models/test-model:generateContent";
    private final ObjectMapper mapper = new JsonMapper();
    private final Validator validator = Validation.buildDefaultValidatorFactory().getValidator();

    @Test
    void extractsExamsAndAvailabilityFromTypedText() throws Exception {
        TestContext context = context("safe-key");
        context.server.expect(requestTo(URL))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Monday evening")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Java exam")))
                .andRespond(withSuccess(geminiResponse(validPayload()), MediaType.APPLICATION_JSON));

        GeneratedPlannerInputPayload payload = context.extractor.extract(
                "Monday evening",
                "Java exam",
                List.of(new StudyTopicContext(1L, "Java Programming", "Collections", false)));

        assertEquals("Java Programming", payload.getExams().get(0).getSubject());
        assertEquals(List.of("Collections"), payload.getExams().get(0).getUnits());
        context.server.verify();
    }

    @Test
    void invalidModelOutputIsRejected() throws Exception {
        TestContext context = context("safe-key");
        context.server.expect(requestTo(URL))
                .andRespond(withSuccess(geminiResponse("{\"exams\":[]}"), MediaType.APPLICATION_JSON));

        assertThrows(AiGenerationException.class, () -> context.extractor.extract(
                "Monday evening", "Java exam", List.of()));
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
        properties.setMaxOutputTokens(2048);
        properties.setThinkingLevel("minimal");
        RestClient.Builder builder = RestClient.builder();
        GeminiPlannerInputExtractor extractor = new GeminiPlannerInputExtractor(
                properties, builder, mapper, validator);
        return new TestContext(extractor, MockRestServiceServer.bindTo(builder).build());
    }

    private String validPayload() throws JacksonException {
        return mapper.writeValueAsString(Map.of(
                "exams", List.of(Map.of(
                        "subject", "Java Programming",
                        "examDate", LocalDate.now().plusDays(10).toString(),
                        "units", List.of("Collections"))),
                "weeklyAvailability", List.of(Map.of(
                        "dayOfWeek", "MONDAY",
                        "startTime", "17:00:00",
                        "endTime", "19:00:00"))));
    }

    private String geminiResponse(String text) throws JacksonException {
        return mapper.writeValueAsString(Map.of("candidates", List.of(Map.of("content",
                Map.of("parts", List.of(Map.of("text", text)))))));
    }

    private record TestContext(GeminiPlannerInputExtractor extractor, MockRestServiceServer server) {
    }
}
