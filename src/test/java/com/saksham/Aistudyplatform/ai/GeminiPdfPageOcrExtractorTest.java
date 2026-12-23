package com.saksham.Aistudyplatform.ai;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.jsonPath;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withTooManyRequests;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.List;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.encryption.AccessPermission;
import org.apache.pdfbox.pdmodel.encryption.StandardProtectionPolicy;
import org.apache.pdfbox.pdmodel.graphics.image.LosslessFactory;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import com.saksham.Aistudyplatform.exception.AiRateLimitException;
import com.saksham.Aistudyplatform.exception.SyllabusExtractionException;

import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

class GeminiPdfPageOcrExtractorTest {

    private static final String BASE_URL = "https://gemini.example.test";
    private static final String MODEL = "test-model";
    private static final String API_KEY = "test-api-key";
    private static final String GENERATION_URL = BASE_URL + "/v1beta/models/" + MODEL + ":generateContent";

    private final ObjectMapper objectMapper = new JsonMapper();

    @Test
    void rendersImagePagesAndExtractsTranscribedText() throws Exception {
        TestContext context = testContext(0);
        context.server.expect(requestTo(GENERATION_URL))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("x-goog-api-key", API_KEY))
                .andExpect(jsonPath("$.contents[0].parts[2].inlineData.mimeType").value("image/jpeg"))
                .andExpect(jsonPath("$.generationConfig.responseSchema.type").value("ARRAY"))
                .andRespond(withSuccess(
                        geminiResponse("[{\"pageNumber\":1,\"text\":\"Unit 1 Java OOP\"}]"),
                        MediaType.APPLICATION_JSON));

        MockMultipartFile file = new MockMultipartFile(
                "file", "scan.pdf", "application/pdf", scannedPdfBytes());

        var pages = context.extractor.extractText(file, List.of(1));

        assertEquals(1, pages.size());
        assertEquals(1, pages.get(0).getPageNumber());
        assertEquals("Unit 1 Java OOP", pages.get(0).getText());
        context.server.verify();
    }

    @Test
    void rateLimitThrowsAiRateLimitException() throws Exception {
        TestContext context = testContext(0);
        context.server.expect(requestTo(GENERATION_URL)).andRespond(withTooManyRequests());

        MockMultipartFile file = new MockMultipartFile(
                "file", "scan.pdf", "application/pdf", scannedPdfBytes());

        assertThrows(AiRateLimitException.class,
                () -> context.extractor.extractText(file, List.of(1)));
        context.server.verify();
    }

    @Test
    void rejectsOversizedRenderedPageBeforeAllocatingImage() throws Exception {
        TestContext context = testContext(0, 1000);
        MockMultipartFile file = new MockMultipartFile(
                "file", "large-page.pdf", "application/pdf", oversizedPagePdfBytes());

        assertThrows(SyllabusExtractionException.class,
                () -> context.extractor.extractText(file, List.of(1)));
        context.server.verify();
    }

    @Test
    void allowsEncryptedPdfThatOpensWithoutPasswordForOcr() throws Exception {
        TestContext context = testContext(0);
        context.server.expect(requestTo(GENERATION_URL))
                .andRespond(withSuccess(
                        geminiResponse("[{\"pageNumber\":1,\"text\":\"Unit 1 Java\"}]"),
                        MediaType.APPLICATION_JSON));
        MockMultipartFile file = new MockMultipartFile(
                "file", "restricted-scan.pdf", "application/pdf", encryptedPdfBytes(""));

        var pages = context.extractor.extractText(file, List.of(1));

        assertEquals("Unit 1 Java", pages.get(0).getText());
        context.server.verify();
    }

    @Test
    void rejectsPasswordRequiredPdfBeforeOcrRequest() throws Exception {
        TestContext context = testContext(0);
        MockMultipartFile file = new MockMultipartFile(
                "file", "protected-scan.pdf", "application/pdf", encryptedPdfBytes("user-secret"));

        assertThrows(SyllabusExtractionException.class,
                () -> context.extractor.extractText(file, List.of(1)));
        context.server.verify();
    }

    private byte[] scannedPdfBytes() throws IOException {
        BufferedImage image = new BufferedImage(100, 100, BufferedImage.TYPE_INT_RGB);
        Graphics2D graphics = image.createGraphics();
        graphics.setColor(Color.WHITE);
        graphics.fillRect(0, 0, 100, 100);
        graphics.setColor(Color.BLACK);
        graphics.drawString("Java", 10, 50);
        graphics.dispose();

        try (PDDocument document = new PDDocument();
                ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            PDPage page = new PDPage();
            document.addPage(page);
            var pdImage = LosslessFactory.createFromImage(document, image);
            try (PDPageContentStream content = new PDPageContentStream(document, page)) {
                content.drawImage(pdImage, 20, 600);
            }
            document.save(output);
            return output.toByteArray();
        }
    }

    private byte[] oversizedPagePdfBytes() throws IOException {
        try (PDDocument document = new PDDocument();
                ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            PDPage page = new PDPage(new PDRectangle(10000, 10000));
            document.addPage(page);
            try (PDPageContentStream content = new PDPageContentStream(document, page)) {
                content.moveTo(100, 100);
                content.lineTo(200, 200);
                content.stroke();
            }
            document.save(output);
            return output.toByteArray();
        }
    }

    private byte[] encryptedPdfBytes(String userPassword) throws IOException {
        try (PDDocument document = Loader.loadPDF(scannedPdfBytes());
                ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            AccessPermission permission = new AccessPermission();
            permission.setCanPrint(false);
            StandardProtectionPolicy policy = new StandardProtectionPolicy("owner-secret", userPassword, permission);
            policy.setEncryptionKeyLength(128);
            document.protect(policy);
            document.save(output);
            return output.toByteArray();
        }
    }

    private TestContext testContext(int maxRetries) {
        return testContext(maxRetries, 12_000_000L);
    }

    private TestContext testContext(int maxRetries, long maxRenderedPixels) {
        AiProperties properties = new AiProperties();
        properties.setApiKey(API_KEY);
        properties.setBaseUrl(BASE_URL);
        properties.setModel(MODEL);
        properties.setConnectTimeoutMs(1000);
        properties.setReadTimeoutMs(1000);
        properties.setMaxRetries(maxRetries);
        properties.setRetryDelayMs(0);
        properties.setMaxOutputTokens(512);
        properties.setThinkingLevel("minimal");

        RestClient.Builder builder = RestClient.builder();
        GeminiPdfPageOcrExtractor extractor = new GeminiPdfPageOcrExtractor(
                properties, builder, objectMapper, maxRenderedPixels);
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        return new TestContext(extractor, server);
    }

    private String geminiResponse(String ocrJson) throws Exception {
        return "{\"candidates\":[{\"content\":{\"parts\":[{\"text\":"
                + objectMapper.writeValueAsString(ocrJson)
                + "}]}}]}";
    }

    private record TestContext(GeminiPdfPageOcrExtractor extractor, MockRestServiceServer server) {
    }
}
