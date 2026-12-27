package com.saksham.Aistudyplatform.moodle;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import com.saksham.Aistudyplatform.exception.InvalidMoodleConnectionException;
import com.saksham.Aistudyplatform.exception.MoodleUnavailableException;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@Component
public class HttpMoodleClient implements MoodleClient {

    private static final Logger LOGGER = LoggerFactory.getLogger(HttpMoodleClient.class);
    private static final int MAX_REDIRECTS = 3;
    private static final String SITE_INFO_FUNCTION = "core_webservice_get_site_info";

    private final MoodleUrlValidator moodleUrlValidator;
    private final ObjectMapper objectMapper;
    private final HttpClient httpClient;
    private final Duration readTimeout;

    public HttpMoodleClient(
            MoodleUrlValidator moodleUrlValidator,
            ObjectMapper objectMapper,
            @Value("${moodle.connect-timeout-ms:5000}") long connectTimeoutMs,
            @Value("${moodle.read-timeout-ms:15000}") long readTimeoutMs) {
        this.moodleUrlValidator = moodleUrlValidator;
        this.objectMapper = objectMapper;
        this.readTimeout = Duration.ofMillis(readTimeoutMs);
        this.httpClient = HttpClient.newBuilder()
                .followRedirects(HttpClient.Redirect.NEVER)
                .connectTimeout(Duration.ofMillis(connectTimeoutMs))
                .build();
    }

    @Override
    public MoodleSiteInfo getSiteInfo(String siteUrl, String token) {
        String currentUrl = siteUrl;
        for (int redirect = 0; redirect <= MAX_REDIRECTS; redirect++) {
            HttpResponse<String> response = postSiteInfo(currentUrl, token);
            int status = response.statusCode();
            if (status >= 300 && status < 400) {
                currentUrl = redirectedSiteUrl(currentUrl, response);
                continue;
            }
            if (status < 200 || status >= 300) {
                LOGGER.warn("Moodle site info failed with HTTP status {}", status);
                throw new MoodleUnavailableException("Moodle could not be reached");
            }
            return parseSiteInfo(response.body());
        }
        throw new InvalidMoodleConnectionException("Moodle site redirected too many times");
    }

    private HttpResponse<String> postSiteInfo(String siteUrl, String token) {
        String body = "wstoken=" + encode(token)
                + "&wsfunction=" + encode(SITE_INFO_FUNCTION)
                + "&moodlewsrestformat=json";
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(siteUrl + "/webservice/rest/server.php"))
                .timeout(readTimeout)
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build();
        try {
            return httpClient.send(request, HttpResponse.BodyHandlers.ofString());
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new MoodleUnavailableException("Moodle request was interrupted", exception);
        } catch (IOException exception) {
            LOGGER.warn("Moodle site info request failed: {}", exception.getClass().getSimpleName());
            throw new MoodleUnavailableException("Moodle could not be reached", exception);
        }
    }

    private String redirectedSiteUrl(String currentUrl, HttpResponse<String> response) {
        String location = response.headers().firstValue("Location").orElse("");
        if (location.isBlank()) {
            throw new InvalidMoodleConnectionException("Moodle site returned an unsafe redirect");
        }
        URI resolved = URI.create(currentUrl).resolve(location);
        String redirected = moodleUrlValidator.validateAndNormalize(stripRestPath(resolved.toString()));
        LOGGER.info("Moodle connection check followed a redirect to host {}", URI.create(redirected).getHost());
        return redirected;
    }

    private String stripRestPath(String url) {
        String marker = "/webservice/rest/server.php";
        int index = url.indexOf(marker);
        if (index >= 0) {
            return url.substring(0, index);
        }
        return url;
    }

    private MoodleSiteInfo parseSiteInfo(String body) {
        if (body == null || body.isBlank()) {
            throw new MoodleUnavailableException("Moodle returned an empty response");
        }
        JsonNode root;
        try {
            root = objectMapper.readTree(body);
        } catch (RuntimeException exception) {
            throw new MoodleUnavailableException("Moodle returned an unreadable response");
        }
        if (root.hasNonNull("exception") || root.hasNonNull("errorcode")) {
            String errorCode = root.path("errorcode").asText("");
            LOGGER.warn("Moodle rejected the connection check: {}", errorCode);
            throw new InvalidMoodleConnectionException(
                    "Moodle rejected this token, or web services are not enabled for this site");
        }
        String siteName = root.path("sitename").asText("");
        if (siteName.isBlank()) {
            throw new MoodleUnavailableException("Moodle returned an unreadable response");
        }
        return new MoodleSiteInfo(siteName, readDownloadFiles(root), readFunctions(root));
    }

    private boolean readDownloadFiles(JsonNode root) {
        JsonNode downloadFiles = root.path("downloadfiles");
        if (downloadFiles.isBoolean()) {
            return downloadFiles.asBoolean();
        }
        return downloadFiles.asInt(0) == 1;
    }

    private List<String> readFunctions(JsonNode root) {
        List<String> functions = new ArrayList<>();
        JsonNode functionNodes = root.path("functions");
        if (!functionNodes.isArray()) {
            return functions;
        }
        for (JsonNode functionNode : functionNodes) {
            String name = functionNode.path("name").asText("");
            if (!name.isBlank()) {
                functions.add(name);
            }
        }
        return functions;
    }

    private String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }
}
