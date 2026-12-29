package com.saksham.Aistudyplatform.ai;

import java.net.http.HttpTimeoutException;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;

import org.slf4j.Logger;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.util.StringUtils;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

import com.saksham.Aistudyplatform.exception.AiGenerationException;
import com.saksham.Aistudyplatform.exception.AiRateLimitException;
import com.saksham.Aistudyplatform.exception.AiTimeoutException;

import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/**
 * Shared Gemini HTTP, configuration, retry, and response-extraction helpers.
 */
final class GeminiClientSupport {

    private GeminiClientSupport() {
    }

    static RestClient.Builder configureTimeouts(
            RestClient.Builder builder,
            AiProperties aiProperties) {
        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(Duration.ofMillis(aiProperties.getConnectTimeoutMs()));
        requestFactory.setReadTimeout(Duration.ofMillis(aiProperties.getReadTimeoutMs()));
        return builder.requestFactory(requestFactory);
    }

    static String generationUrl(AiProperties aiProperties) {
        return aiProperties.getBaseUrl().replaceAll("/+$", "")
                + "/v1beta/models/"
                + aiProperties.getModel()
                + ":generateContent";
    }

    static Map<String, Object> jsonGenerationConfig(
            AiProperties aiProperties,
            int minOutputTokens,
            Map<String, Object> responseSchema) {
        Map<String, Object> generationConfig = new LinkedHashMap<>();
        generationConfig.put("maxOutputTokens", Math.max(aiProperties.getMaxOutputTokens(), minOutputTokens));
        generationConfig.put("responseMimeType", "application/json");
        generationConfig.put("responseSchema", responseSchema);
        if (StringUtils.hasText(aiProperties.getThinkingLevel())) {
            generationConfig.put("thinkingConfig", Map.of("thinkingLevel", aiProperties.getThinkingLevel()));
        } else if (aiProperties.getThinkingBudget() != null) {
            generationConfig.put("thinkingConfig", Map.of("thinkingBudget", aiProperties.getThinkingBudget()));
        }
        return generationConfig;
    }

    static String escapeXmlTags(String value) {
        if (value == null) {
            return "";
        }
        return value.replace("<", "&lt;").replace(">", "&gt;");
    }

    static String extractFirstCandidateText(
            ObjectMapper objectMapper,
            String responseBody,
            String emptyMessage) {
        if (!StringUtils.hasText(responseBody)) {
            throw new AiGenerationException("AI service returned an empty response");
        }
        try {
            JsonNode root = objectMapper.readTree(responseBody);
            JsonNode candidates = root.path("candidates");
            if (!candidates.isArray() || candidates.isEmpty()) {
                throw new AiGenerationException(emptyMessage);
            }
            String text = candidates.get(0)
                    .path("content")
                    .path("parts")
                    .path(0)
                    .path("text")
                    .asText();
            if (!StringUtils.hasText(text)) {
                throw new AiGenerationException(emptyMessage);
            }
            return text;
        } catch (JacksonException exception) {
            throw new AiGenerationException("AI service returned invalid data", exception);
        }
    }

    static <T> T postWithRetries(
            AiProperties aiProperties,
            RestClient.Builder restClientBuilder,
            Logger logger,
            String operationLabel,
            String requestBody,
            Function<String, T> responseParser) {
        try {
            return postWithRetriesAtUrl(
                    aiProperties,
                    restClientBuilder,
                    logger,
                    operationLabel,
                    generationUrl(aiProperties),
                    requestBody,
                    responseParser);
        } catch (RuntimeException exception) {
            return fallbackOrRethrow(
                    aiProperties,
                    restClientBuilder,
                    logger,
                    operationLabel,
                    requestBody,
                    responseParser,
                    exception);
        }
    }

    static <T> T fallbackOrRethrow(
            AiProperties aiProperties,
            RestClient.Builder restClientBuilder,
            Logger logger,
            String operationLabel,
            String requestBody,
            Function<String, T> responseParser,
            RuntimeException original) {
        if (!isGrokFallbackEligible(original)) {
            throw original;
        }
        Optional<T> fallback = tryGrokFallback(
                aiProperties,
                restClientBuilder,
                logger,
                operationLabel,
                requestBody,
                responseParser);
        if (fallback.isPresent()) {
            return fallback.get();
        }
        throw original;
    }

    static boolean isGrokFallbackEligible(RuntimeException exception) {
        if (exception instanceof AiRateLimitException || exception instanceof AiTimeoutException) {
            return true;
        }
        if (!(exception instanceof AiGenerationException)) {
            return false;
        }
        String message = exception.getMessage();
        return "AI service returned an unsuccessful response".equals(message)
                || "AI service could not be reached".equals(message)
                || "AI service request failed".equals(message);
    }

    static <T> Optional<T> tryGrokFallback(
            AiProperties aiProperties,
            RestClient.Builder restClientBuilder,
            Logger logger,
            String operationLabel,
            String requestBody,
            Function<String, T> responseParser) {
        if (!StringUtils.hasText(aiProperties.getXaiApiKey())) {
            return Optional.empty();
        }
        String prompt = textPrompt(requestBody);
        if (!StringUtils.hasText(prompt)) {
            return Optional.empty();
        }
        try {
            String grokBody = grokRequestBody(aiProperties, prompt, expectsJson(requestBody));
            String responseBody = restClientBuilder.build()
                    .post()
                    .uri(grokUrl(aiProperties))
                    .header("Authorization", "Bearer " + aiProperties.getXaiApiKey())
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(grokBody)
                    .retrieve()
                    .body(String.class);
            String text = extractGrokText(responseBody);
            if (!StringUtils.hasText(text)) {
                logger.warn("Grok {} fallback returned no usable text", operationLabel);
                return Optional.empty();
            }
            logger.warn("Gemini {} failed; answered with Grok fallback", operationLabel);
            return Optional.of(responseParser.apply(wrapAsGeminiResponse(text)));
        } catch (AiGenerationException exception) {
            throw exception;
        } catch (RestClientException exception) {
            logger.warn("Grok {} fallback failed: {}", operationLabel, exceptionType(exception));
            return Optional.empty();
        }
    }

    private static String grokUrl(AiProperties aiProperties) {
        String baseUrl = StringUtils.hasText(aiProperties.getXaiBaseUrl())
                ? aiProperties.getXaiBaseUrl()
                : "https://api.x.ai/v1";
        return baseUrl.replaceAll("/+$", "") + "/chat/completions";
    }

    private static String grokRequestBody(AiProperties aiProperties, String prompt, boolean json) {
        Map<String, Object> request = new LinkedHashMap<>();
        request.put("model", StringUtils.hasText(aiProperties.getXaiModel())
                ? aiProperties.getXaiModel()
                : "grok-4.7");
        String content = json
                ? prompt + "\nReturn only valid JSON. Do not wrap the JSON in Markdown fences."
                : prompt;
        request.put("messages", java.util.List.of(Map.of("role", "user", "content", content)));
        if (json) {
            request.put("response_format", Map.of("type", "json_object"));
        }
        try {
            return new ObjectMapper().writeValueAsString(request);
        } catch (JacksonException exception) {
            throw new AiGenerationException("Could not prepare Grok fallback request", exception);
        }
    }

    private static String textPrompt(String requestBody) {
        if (!StringUtils.hasText(requestBody)) {
            return "";
        }
        try {
            JsonNode contents = new ObjectMapper().readTree(requestBody).path("contents");
            if (!contents.isArray()) {
                return "";
            }
            StringBuilder prompt = new StringBuilder();
            for (JsonNode content : contents) {
                JsonNode parts = content.path("parts");
                if (!parts.isArray()) {
                    continue;
                }
                for (JsonNode part : parts) {
                    if (part.has("inlineData") || part.has("inline_data") || part.has("fileData")) {
                        return "";
                    }
                    String text = part.path("text").asText("");
                    if (StringUtils.hasText(text)) {
                        if (!prompt.isEmpty()) {
                            prompt.append('\n');
                        }
                        prompt.append(text);
                    }
                }
            }
            return prompt.toString();
        } catch (JacksonException exception) {
            return "";
        }
    }

    private static boolean expectsJson(String requestBody) {
        try {
            String mimeType = new ObjectMapper().readTree(requestBody)
                    .path("generationConfig")
                    .path("responseMimeType")
                    .asText("");
            return "application/json".equals(mimeType);
        } catch (JacksonException exception) {
            return false;
        }
    }

    private static String extractGrokText(String responseBody) {
        if (!StringUtils.hasText(responseBody)) {
            return "";
        }
        try {
            JsonNode content = new ObjectMapper().readTree(responseBody)
                    .path("choices")
                    .path(0)
                    .path("message")
                    .path("content");
            String text = content.isArray() ? joinContentParts(content) : content.asText("");
            return stripMarkdownFence(text);
        } catch (JacksonException exception) {
            return "";
        }
    }

    private static String joinContentParts(JsonNode content) {
        StringBuilder text = new StringBuilder();
        for (JsonNode part : content) {
            String value = part.path("text").asText("");
            if (StringUtils.hasText(value)) {
                text.append(value);
            }
        }
        return text.toString();
    }

    private static String stripMarkdownFence(String text) {
        String trimmed = text == null ? "" : text.trim();
        if (!trimmed.startsWith("```")) {
            return trimmed;
        }
        int firstNewline = trimmed.indexOf('\n');
        if (firstNewline < 0) {
            return trimmed;
        }
        String withoutStart = trimmed.substring(firstNewline + 1);
        int fence = withoutStart.lastIndexOf("```");
        return fence < 0 ? withoutStart.trim() : withoutStart.substring(0, fence).trim();
    }

    private static String wrapAsGeminiResponse(String text) {
        try {
            return new ObjectMapper().writeValueAsString(Map.of(
                    "candidates", java.util.List.of(Map.of(
                            "content", Map.of("parts", java.util.List.of(Map.of("text", text)))))));
        } catch (JacksonException exception) {
            throw new AiGenerationException("Could not read Grok fallback response", exception);
        }
    }

    static <T> T postWithRetriesAtUrl(
            AiProperties aiProperties,
            RestClient.Builder restClientBuilder,
            Logger logger,
            String operationLabel,
            String url,
            String requestBody,
            Function<String, T> responseParser) {
        if (!StringUtils.hasText(aiProperties.getApiKey())) {
            throw new AiGenerationException("AI service is not configured");
        }

        int maxAttempts = Math.max(0, aiProperties.getMaxRetries()) + 1;

        for (int attempt = 1; attempt <= maxAttempts; attempt++) {
            try {
                String responseBody = restClientBuilder.build()
                        .post()
                        .uri(url)
                        .header("x-goog-api-key", aiProperties.getApiKey())
                        .contentType(MediaType.APPLICATION_JSON)
                        .body(requestBody)
                        .retrieve()
                        .body(String.class);
                return responseParser.apply(responseBody);
            } catch (RestClientResponseException exception) {
                int status = exception.getStatusCode().value();
                String safeDetail = safeErrorMessage(exception.getResponseBodyAsString());
                logger.warn("Gemini {} response failure (attempt {}/{}; status={}): {}{}",
                        operationLabel, attempt, maxAttempts, status, exceptionType(exception),
                        safeDetail.isEmpty() ? "" : " - " + safeDetail);
                if ((status == 429 || status >= 500) && attempt < maxAttempts) {
                    waitBeforeRetry(aiProperties.getRetryDelayMs());
                    continue;
                }
                if (status == 429) {
                    throw new AiRateLimitException("AI service is rate limited");
                }
                throw new AiGenerationException("AI service returned an unsuccessful response", exception);
            } catch (RestClientException exception) {
                boolean isTimeout = hasTimeoutCause(exception);
                boolean retryable = !isTimeout && exception instanceof ResourceAccessException;
                logger.warn("Gemini {} client failure (attempt {}/{}): {}",
                        operationLabel, attempt, maxAttempts, exceptionType(exception));
                if (retryable && attempt < maxAttempts) {
                    waitBeforeRetry(aiProperties.getRetryDelayMs());
                    continue;
                }
                if (isTimeout) {
                    throw new AiTimeoutException("AI service timed out");
                }
                if (exception instanceof ResourceAccessException) {
                    throw new AiGenerationException("AI service could not be reached", exception);
                }
                throw new AiGenerationException("AI service request failed", exception);
            } catch (AiGenerationException exception) {
                logger.warn("Gemini {} response validation failure (attempt {}/{}): {}",
                        operationLabel, attempt, maxAttempts, exception.getMessage());
                if (attempt < maxAttempts) {
                    waitBeforeRetry(aiProperties.getRetryDelayMs());
                    continue;
                }
                throw exception;
            }
        }

        throw new AiGenerationException("AI service request failed");
    }

    private static void waitBeforeRetry(long retryDelayMs) {
        if (retryDelayMs <= 0) {
            return;
        }
        try {
            Thread.sleep(retryDelayMs);
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new AiGenerationException("AI request retry was interrupted", exception);
        }
    }

    private static boolean hasTimeoutCause(Throwable exception) {
        Throwable current = exception;
        while (current != null) {
            if (current instanceof java.net.SocketTimeoutException
                    || current instanceof HttpTimeoutException) {
                return true;
            }
            current = current.getCause();
        }
        return false;
    }

    private static String safeErrorMessage(String responseBody) {
        if (!StringUtils.hasText(responseBody)) {
            return "";
        }
        try {
            JsonNode root = new ObjectMapper().readTree(responseBody);
            String message = root.path("error").path("message").asText("");
            String cleaned = message.replaceAll("\\s+", " ").trim();
            return cleaned.length() <= 180 ? cleaned : cleaned.substring(0, 180) + "...";
        } catch (JacksonException exception) {
            return "";
        }
    }

    private static String exceptionType(Throwable exception) {
        Throwable cause = exception.getCause();
        return cause == null
                ? exception.getClass().getSimpleName()
                : exception.getClass().getSimpleName() + " (cause: "
                        + cause.getClass().getSimpleName() + ")";
    }
}
