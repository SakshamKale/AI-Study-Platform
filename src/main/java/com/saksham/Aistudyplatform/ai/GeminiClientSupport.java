package com.saksham.Aistudyplatform.ai;

import java.net.http.HttpTimeoutException;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;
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
        return postWithRetriesAtUrl(
                aiProperties,
                restClientBuilder,
                logger,
                operationLabel,
                generationUrl(aiProperties),
                requestBody,
                responseParser);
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
