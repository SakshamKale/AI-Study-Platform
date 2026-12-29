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

import com.saksham.Aistudyplatform.exception.AiGenerationException;
import com.saksham.Aistudyplatform.exception.AiRateLimitException;

import tools.jackson.databind.json.JsonMapper;

class GeminiEmbeddingClientTest {

    private static final String BASE_URL = "https://gemini.example.test";
    private static final String MODEL = "gemini-embedding-2";
    private static final String API_KEY = "test-api-key";
    private static final String URL = BASE_URL + "/v1beta/models/" + MODEL + ":batchEmbedContents";

    @Test
    void embedsBatchAndSendsConfiguredModelAndDimensions() {
        TestContext context = testContext(API_KEY, 3);
        context.server.expect(requestTo(URL))
                .andExpect(header("x-goog-api-key", API_KEY))
                .andExpect(jsonPath("$.requests.length()").value(2))
                .andExpect(jsonPath("$.requests[0].model").value("models/" + MODEL))
                .andExpect(jsonPath("$.requests[0].output_dimensionality").value(3))
                .andExpect(jsonPath("$.requests[0].content.parts[0].text").value("title: java.pdf | text: Classes"))
                .andRespond(withSuccess(
                        "{\"embeddings\":[{\"values\":[0.1,0.2,0.3]},{\"values\":[0.4,0.5,0.6]}]}",
                        MediaType.APPLICATION_JSON));

        List<float[]> vectors = context.client.embed(List.of(
                "title: java.pdf | text: Classes",
                "title: java.pdf | text: Inheritance"));

        assertEquals(2, vectors.size());
        assertEquals(3, vectors.get(0).length);
        assertEquals(0.1f, vectors.get(0)[0], 0.00001f);
        assertEquals(0.6f, vectors.get(1)[2], 0.00001f);
        context.server.verify();
    }

    @Test
    void rejectsResponseWithWrongVectorSize() {
        TestContext context = testContext(API_KEY, 3);
        context.server.expect(requestTo(URL))
                .andRespond(withSuccess("{\"embeddings\":[{\"values\":[0.1,0.2]}]}",
                        MediaType.APPLICATION_JSON));

        assertThrows(AiGenerationException.class,
                () -> context.client.embed(List.of("title: java.pdf | text: Classes")));
        context.server.verify();
    }

    @Test
    void rateLimitDoesNotFallBackToGrok() {
        TestContext context = testContext(API_KEY, 3);
        context.properties.setXaiApiKey("xai-safe-key");
        context.properties.setXaiBaseUrl("https://xai.example.test/v1");
        context.server.expect(requestTo(URL))
                .andRespond(withTooManyRequests());

        assertThrows(AiRateLimitException.class,
                () -> context.client.embed(List.of("title: java.pdf | text: Classes")));
        context.server.verify();
    }

    @Test
    void blankApiKeyFailsWithoutSendingRequest() {
        TestContext context = testContext(" ", 3);

        assertThrows(AiGenerationException.class,
                () -> context.client.embed(List.of("title: java.pdf | text: Classes")));
        context.server.verify();
    }

    private TestContext testContext(String apiKey, int dimensions) {
        AiProperties properties = new AiProperties();
        properties.setApiKey(apiKey);
        properties.setBaseUrl(BASE_URL);
        properties.setEmbeddingModel(MODEL);
        properties.setEmbeddingDimensions(dimensions);
        properties.setConnectTimeoutMs(1000);
        properties.setReadTimeoutMs(1000);
        properties.setMaxRetries(0);
        properties.setRetryDelayMs(0);

        RestClient.Builder builder = RestClient.builder();
        GeminiEmbeddingClient client = new GeminiEmbeddingClient(properties, builder, new JsonMapper());
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        return new TestContext(client, server, properties);
    }

    private record TestContext(
            GeminiEmbeddingClient client,
            MockRestServiceServer server,
            AiProperties properties) {
    }
}
