package com.saksham.Aistudyplatform.ai;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestClient;

import com.saksham.Aistudyplatform.exception.AiGenerationException;

import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@Component
public class GeminiEmbeddingClient {

    private static final Logger LOGGER = LoggerFactory.getLogger(GeminiEmbeddingClient.class);

    private final AiProperties aiProperties;
    private final RestClient.Builder restClientBuilder;
    private final ObjectMapper objectMapper;

    public GeminiEmbeddingClient(
            AiProperties aiProperties,
            RestClient.Builder restClientBuilder,
            ObjectMapper objectMapper) {
        this.aiProperties = aiProperties;
        this.restClientBuilder = GeminiClientSupport.configureTimeouts(restClientBuilder, aiProperties);
        this.objectMapper = objectMapper;
    }

    public List<float[]> embed(List<String> texts) {
        if (texts == null || texts.isEmpty()) {
            return List.of();
        }

        String requestBody = serializeRequest(texts);
        String url = aiProperties.getBaseUrl().replaceAll("/+$", "")
                + "/v1beta/models/"
                + aiProperties.getEmbeddingModel()
                + ":batchEmbedContents";

        return GeminiClientSupport.postWithRetriesAtUrl(
                aiProperties,
                restClientBuilder,
                LOGGER,
                "embedding",
                url,
                requestBody,
                responseBody -> parseEmbeddings(responseBody, texts.size()));
    }

    private String serializeRequest(List<String> texts) {
        List<Map<String, Object>> requests = new ArrayList<>();
        for (String text : texts) {
            if (!StringUtils.hasText(text)) {
                throw new AiGenerationException("Cannot create an embedding for empty text");
            }
            Map<String, Object> content = Map.of("parts", List.of(Map.of("text", text)));
            Map<String, Object> request = new LinkedHashMap<>();
            request.put("model", "models/" + aiProperties.getEmbeddingModel());
            request.put("content", content);
            request.put("output_dimensionality", aiProperties.getEmbeddingDimensions());
            requests.add(request);
        }

        try {
            return objectMapper.writeValueAsString(Map.of("requests", requests));
        } catch (JacksonException exception) {
            throw new AiGenerationException("Unable to prepare the embedding request", exception);
        }
    }

    private List<float[]> parseEmbeddings(String responseBody, int expectedCount) {
        if (!StringUtils.hasText(responseBody)) {
            throw new AiGenerationException("AI service returned an empty embedding response");
        }

        try {
            JsonNode embeddings = objectMapper.readTree(responseBody).path("embeddings");
            if (!embeddings.isArray() || embeddings.size() != expectedCount) {
                throw new AiGenerationException("AI service returned an incomplete embedding response");
            }

            List<float[]> result = new ArrayList<>(expectedCount);
            for (JsonNode embedding : embeddings) {
                JsonNode values = embedding.path("values");
                if (!values.isArray() || values.size() != aiProperties.getEmbeddingDimensions()) {
                    throw new AiGenerationException("AI service returned an invalid embedding size");
                }

                float[] vector = new float[values.size()];
                for (int index = 0; index < values.size(); index++) {
                    JsonNode value = values.get(index);
                    if (!value.isNumber() || !Double.isFinite(value.doubleValue())) {
                        throw new AiGenerationException("AI service returned invalid embedding values");
                    }
                    vector[index] = value.floatValue();
                    if (!Float.isFinite(vector[index])) {
                        throw new AiGenerationException("AI service returned invalid embedding values");
                    }
                }
                result.add(vector);
            }
            return result;
        } catch (JacksonException exception) {
            throw new AiGenerationException("AI service returned invalid embedding data", exception);
        }
    }
}
