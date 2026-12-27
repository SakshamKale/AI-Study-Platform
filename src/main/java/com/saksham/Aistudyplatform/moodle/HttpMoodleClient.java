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
        return post(siteUrl, token, SITE_INFO_FUNCTION, "");
    }

    private HttpResponse<String> post(String siteUrl, String token, String function, String extraForm) {
        String body = "wstoken=" + encode(token)
                + "&wsfunction=" + encode(function)
                + "&moodlewsrestformat=json";
        if (extraForm != null && !extraForm.isBlank()) {
            body = body + "&" + extraForm;
        }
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
        return new MoodleSiteInfo(
                siteName,
                root.path("userid").asLong(0),
                readDownloadFiles(root),
                readFunctions(root));
    }

    @Override
    public List<MoodleCourseSummary> getUserCourses(String siteUrl, String token, long userId) {
        JsonNode root = call(siteUrl, token, "core_enrol_get_users_courses", "userid=" + userId);
        if (!root.isArray()) {
            throw new MoodleUnavailableException("Moodle returned an unreadable course list");
        }
        List<MoodleCourseSummary> courses = new ArrayList<>();
        for (JsonNode course : root) {
            long id = course.path("id").asLong(0);
            if (id <= 0) {
                continue;
            }
            courses.add(new MoodleCourseSummary(
                    id,
                    course.path("shortname").asText(""),
                    course.path("fullname").asText(""),
                    course.path("summary").asText("")));
        }
        return courses;
    }

    @Override
    public List<MoodleSectionSummary> getCourseContents(String siteUrl, String token, long courseId) {
        JsonNode root = call(siteUrl, token, "core_course_get_contents", "courseid=" + courseId);
        if (!root.isArray()) {
            throw new MoodleUnavailableException("Moodle returned unreadable course contents");
        }
        List<MoodleSectionSummary> sections = new ArrayList<>();
        for (JsonNode section : root) {
            List<MoodleModuleSummary> modules = new ArrayList<>();
            JsonNode moduleNodes = section.path("modules");
            if (moduleNodes.isArray()) {
                for (JsonNode module : moduleNodes) {
                    long moduleId = module.path("id").asLong(0);
                    if (moduleId <= 0) {
                        continue;
                    }
                    modules.add(new MoodleModuleSummary(
                            moduleId,
                            module.path("name").asText(""),
                            module.path("modname").asText(""),
                            module.path("description").asText(""),
                            stripQuery(module.path("url").asText("")),
                            readFiles(module.path("contents"))));
                }
            }
            sections.add(new MoodleSectionSummary(
                    section.path("id").asLong(0),
                    section.path("section").asInt(sections.size()),
                    section.path("name").asText(""),
                    section.path("summary").asText(""),
                    List.copyOf(modules)));
        }
        return sections;
    }

    @Override
    public byte[] downloadFile(String siteUrl, String token, String fileUrl) {
        String currentUrl = moodleUrlValidator.validateDownloadUrl(siteUrl, fileUrl);
        for (int redirect = 0; redirect <= MAX_REDIRECTS; redirect++) {
            HttpResponse<byte[]> response = postFile(currentUrl, token);
            int status = response.statusCode();
            if (status >= 300 && status < 400) {
                String location = response.headers().firstValue("Location").orElse("");
                if (location.isBlank()) {
                    throw new InvalidMoodleConnectionException("Moodle file download returned an unsafe redirect");
                }
                String resolved = URI.create(currentUrl).resolve(location).toString();
                currentUrl = moodleUrlValidator.validateDownloadUrl(siteUrl, resolved);
                LOGGER.info("Moodle file download followed a redirect to host {}", URI.create(currentUrl).getHost());
                continue;
            }
            if (status < 200 || status >= 300) {
                LOGGER.warn("Moodle file download failed with HTTP status {}", status);
                throw new MoodleUnavailableException("Moodle could not be reached");
            }
            byte[] body = response.body() == null ? new byte[0] : response.body();
            if (body.length == 0) {
                throw new MoodleUnavailableException("Moodle returned an empty file");
            }
            if (looksLikeMoodleError(body)) {
                throw new InvalidMoodleConnectionException("Moodle did not allow this file download");
            }
            return body;
        }
        throw new InvalidMoodleConnectionException("Moodle file download redirected too many times");
    }

    private HttpResponse<byte[]> postFile(String fileUrl, String token) {
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(fileUrl))
                .timeout(readTimeout)
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString("token=" + encode(token)))
                .build();
        try {
            return httpClient.send(request, HttpResponse.BodyHandlers.ofByteArray());
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new MoodleUnavailableException("Moodle request was interrupted", exception);
        } catch (IOException exception) {
            LOGGER.warn("Moodle file download failed: {}", exception.getClass().getSimpleName());
            throw new MoodleUnavailableException("Moodle could not be reached", exception);
        }
    }

    private List<MoodleFileSummary> readFiles(JsonNode contents) {
        if (contents == null || !contents.isArray()) {
            return List.of();
        }
        List<MoodleFileSummary> files = new ArrayList<>();
        for (JsonNode content : contents) {
            if (!"file".equals(content.path("type").asText("file"))) {
                continue;
            }
            String fileName = content.path("filename").asText("");
            String fileUrl = content.path("fileurl").asText("");
            if (fileName.isBlank() || fileUrl.isBlank() || ".".equals(fileName) || "..".equals(fileName)) {
                continue;
            }
            files.add(new MoodleFileSummary(
                    fileName,
                    fileUrl,
                    content.path("filesize").asLong(0),
                    content.path("mimetype").asText("")));
        }
        return List.copyOf(files);
    }

    private boolean looksLikeMoodleError(byte[] body) {
        if (body.length > 2000 || body[0] != '{') {
            return false;
        }
        String text = new String(body, StandardCharsets.UTF_8);
        return text.contains("\"errorcode\"") || text.contains("\"exception\"");
    }

    private String stripQuery(String url) {
        if (url == null || url.isBlank()) {
            return "";
        }
        int query = url.indexOf('?');
        int fragment = url.indexOf('#');
        int cut = url.length();
        if (query >= 0) {
            cut = Math.min(cut, query);
        }
        if (fragment >= 0) {
            cut = Math.min(cut, fragment);
        }
        return url.substring(0, cut);
    }

    private JsonNode call(String siteUrl, String token, String function, String extraForm) {
        String currentUrl = siteUrl;
        for (int redirect = 0; redirect <= MAX_REDIRECTS; redirect++) {
            HttpResponse<String> response = post(currentUrl, token, function, extraForm);
            int status = response.statusCode();
            if (status >= 300 && status < 400) {
                currentUrl = redirectedSiteUrl(currentUrl, response);
                continue;
            }
            if (status < 200 || status >= 300) {
                LOGGER.warn("Moodle {} failed with HTTP status {}", function, status);
                throw new MoodleUnavailableException("Moodle could not be reached");
            }
            return parseJson(response.body(), function);
        }
        throw new InvalidMoodleConnectionException("Moodle site redirected too many times");
    }

    private JsonNode parseJson(String body, String function) {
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
            LOGGER.warn("Moodle rejected {}: {}", function, root.path("errorcode").asText(""));
            throw new InvalidMoodleConnectionException(
                    "Moodle rejected this token, or web services are not enabled for this site");
        }
        return root;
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
