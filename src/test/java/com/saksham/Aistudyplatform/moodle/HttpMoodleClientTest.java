package com.saksham.Aistudyplatform.moodle;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.saksham.Aistudyplatform.exception.InvalidMoodleConnectionException;
import com.sun.net.httpserver.HttpServer;

import tools.jackson.databind.ObjectMapper;

class HttpMoodleClientTest {

    private HttpServer server;
    private HttpMoodleClient client;
    private String lastBody;

    @BeforeEach
    void setUp() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.start();
        MoodleUrlValidator validator = new MoodleUrlValidator(InetAddress::getAllByName);
        client = new HttpMoodleClient(validator, new ObjectMapper(), 2000, 2000);
    }

    @AfterEach
    void tearDown() {
        server.stop(0);
    }

    @Test
    void postsTokenInTheBodyAndReadsSiteInfo() {
        server.createContext("/webservice/rest/server.php", exchange -> {
            lastBody = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            byte[] response = """
                    {"sitename":"Campus Moodle","downloadfiles":1,"functions":[{"name":"core_course_get_contents"}]}
                    """.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, response.length);
            try (OutputStream output = exchange.getResponseBody()) {
                output.write(response);
            }
        });

        MoodleSiteInfo siteInfo = client.getSiteInfo(baseUrl(), "secret-token");

        assertEquals("Campus Moodle", siteInfo.siteName());
        assertTrue(siteInfo.downloadFiles());
        assertEquals("core_course_get_contents", siteInfo.functions().get(0));
        assertTrue(lastBody.contains("wstoken=secret-token"));
        assertFalse(baseUrl().contains("secret-token"));
    }

    @Test
    void invalidTokenBecomesASafeConnectionError() {
        server.createContext("/webservice/rest/server.php", exchange -> {
            byte[] response = """
                    {"exception":"moodle_exception","errorcode":"invalidtoken","message":"Invalid token"}
                    """.getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(200, response.length);
            try (OutputStream output = exchange.getResponseBody()) {
                output.write(response);
            }
        });

        InvalidMoodleConnectionException exception = assertThrows(
                InvalidMoodleConnectionException.class,
                () -> client.getSiteInfo(baseUrl(), "bad-token"));
        assertFalse(exception.getMessage().contains("bad-token"));
    }

    @Test
    void redirectToAPrivateAddressIsRejected() {
        server.createContext("/webservice/rest/server.php", exchange -> {
            exchange.getResponseHeaders().add("Location", "https://127.0.0.1/moodle");
            exchange.sendResponseHeaders(302, -1);
            exchange.close();
        });

        assertThrows(
                InvalidMoodleConnectionException.class,
                () -> client.getSiteInfo(baseUrl(), "secret-token"));
    }

    private String baseUrl() {
        return "http://127.0.0.1:" + server.getAddress().getPort();
    }
}
