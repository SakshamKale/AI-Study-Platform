package com.saksham.Aistudyplatform.ai;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.jsonPath;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import com.saksham.Aistudyplatform.dto.GeneratedStudyPlanPayload;
import com.saksham.Aistudyplatform.dto.StudyAvailabilityWindow;
import com.saksham.Aistudyplatform.dto.StudyContextSnapshot;
import com.saksham.Aistudyplatform.dto.StudyPlanDraftRequest;
import com.saksham.Aistudyplatform.dto.StudySyllabusContext;
import com.saksham.Aistudyplatform.dto.StudySyllabusPageContext;
import com.saksham.Aistudyplatform.dto.StudyTopicContext;
import com.saksham.Aistudyplatform.exception.AiGenerationException;

import jakarta.validation.Validation;
import jakarta.validation.Validator;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

class GeminiStudyPlanGeneratorTest {
    private static final String URL = "https://gemini.example.test/v1beta/models/test-model:generateContent";
    private final ObjectMapper mapper = new JsonMapper();
    private final Validator validator = Validation.buildDefaultValidatorFactory().getValidator();

    @Test
    void sendsStructuredRequestAndParsesStudySessions() throws Exception {
        TestContext context = context("safe-key");
        context.server.expect(requestTo(URL))
                .andExpect(header("x-goog-api-key", "safe-key"))
                .andExpect(jsonPath("$.generationConfig.responseMimeType").value("application/json"))
                .andExpect(jsonPath("$.generationConfig.responseSchema.properties.sessions.type").value("ARRAY"))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("available_slots")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString(LocalDate.now().toString())))
                .andRespond(withSuccess(geminiResponse(validPayloadJson()), MediaType.APPLICATION_JSON));

        GeneratedStudyPlanPayload payload = context.generator.generate(request(), studyContext());

        assertEquals(1, payload.getSessions().size());
        assertEquals("Collections", payload.getSessions().getFirst().getTopic());
        context.server.verify();
    }

    @Test
    void capsOversizedSyllabusContextAndSupportsFeedbackRepair() throws Exception {
        TestContext context = context("safe-key");
        String hugePage = "X".repeat(20000);
        StudyContextSnapshot oversized = new StudyContextSnapshot(
                List.of(new StudyTopicContext(1L, "Java", "Collections", false)),
                List.of(new StudySyllabusContext(9L, "big.pdf",
                        List.of(new StudySyllabusPageContext(1, hugePage)))),
                List.of());

        context.server.expect(requestTo(URL))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("previous_plan")))
                .andExpect(content().string(org.hamcrest.Matchers.not(
                        org.hamcrest.Matchers.containsString("X".repeat(13000)))))
                .andRespond(withSuccess(geminiResponse(validPayloadJson()), MediaType.APPLICATION_JSON));

        GeneratedStudyPlanPayload repaired = context.generator.generateWithFeedback(
                request(), oversized, new GeneratedStudyPlanPayload(), "overlap");

        assertEquals(1, repaired.getSessions().size());
        context.server.verify();
    }

    @Test
    void rejectsMalformedGeneratedSession() throws Exception {
        TestContext context = context("safe-key");
        String invalid = mapper.writeValueAsString(Map.of("sessions", List.of(Map.of(
                "studyDate", LocalDate.now().plusDays(1).toString(),
                "startTime", "17:00",
                "endTime", "18:00",
                "subject", "Java",
                "topic", "Collections",
                "goal", " "))));
        context.server.expect(requestTo(URL))
                .andRespond(withSuccess(geminiResponse(invalid), MediaType.APPLICATION_JSON));

        assertThrows(AiGenerationException.class, () -> context.generator.generate(request(), studyContext()));
        context.server.verify();
    }

    @Test
    void blankApiKeyFailsWithoutSendingHttpRequest() {
        TestContext context = context("");

        assertThrows(AiGenerationException.class, () -> context.generator.generate(request(), studyContext()));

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
        GeminiStudyPlanGenerator generator = new GeminiStudyPlanGenerator(properties, builder, mapper, validator);
        return new TestContext(generator, MockRestServiceServer.bindTo(builder).build());
    }

    private StudyPlanDraftRequest request() {
        return new StudyPlanDraftRequest(LocalDate.now().plusDays(7),
                List.of(new StudyAvailabilityWindow(DayOfWeek.MONDAY,
                        LocalTime.of(17, 0), LocalTime.of(19, 0))));
    }

    private StudyContextSnapshot studyContext() {
        return new StudyContextSnapshot(
                List.of(new StudyTopicContext(1L, "Java", "Collections", false)), List.of(), List.of());
    }

    private String validPayloadJson() throws JacksonException {
        return mapper.writeValueAsString(Map.of("sessions", List.of(Map.of(
                "studyDate", LocalDate.now().plusDays(1).toString(),
                "startTime", "17:00",
                "endTime", "18:00",
                "subject", "Java",
                "topic", "Collections",
                "goal", "Review maps and sets"))));
    }

    private String geminiResponse(String text) throws JacksonException {
        return mapper.writeValueAsString(Map.of("candidates", List.of(Map.of("content",
                Map.of("parts", List.of(Map.of("text", text)))))));
    }

    private record TestContext(GeminiStudyPlanGenerator generator, MockRestServiceServer server) { }
}
