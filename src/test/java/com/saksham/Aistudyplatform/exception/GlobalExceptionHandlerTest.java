package com.saksham.Aistudyplatform.exception;

import static org.junit.jupiter.api.Assertions.assertEquals;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

class GlobalExceptionHandlerTest {

    private final GlobalExceptionHandler exceptionHandler =
            new GlobalExceptionHandler();

    @Test
    void duplicateEmailMapsToConflictResponse() {
        ResponseEntity<String> response = exceptionHandler
                .handleEmailAlreadyRegistered(new EmailAlreadyRegisteredException());

        assertEquals(HttpStatus.CONFLICT, response.getStatusCode());
        assertEquals("Email already registered", response.getBody());
    }

    @Test
    void invalidCredentialsMapToUnauthorizedResponse() {
        ResponseEntity<String> response = exceptionHandler
                .handleInvalidCredentials(new InvalidCredentialsException());

        assertEquals(HttpStatus.UNAUTHORIZED, response.getStatusCode());
        assertEquals("Invalid email or password", response.getBody());
    }

    @Test
    void aiGenerationMapsToBadGatewayResponse() {
        ResponseEntity<String> response = exceptionHandler
                .handleAiGeneration(new AiGenerationException("upstream body must stay private"));

        assertEquals(HttpStatus.BAD_GATEWAY, response.getStatusCode());
        assertEquals("AI note generation failed", response.getBody());
    }

    @Test
    void aiRateLimitMapsToServiceUnavailableResponse() {
        ResponseEntity<String> response = exceptionHandler
                .handleAiRateLimit(new AiRateLimitException("rate limited"));

        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, response.getStatusCode());
        assertEquals("AI service is busy, please try again in a moment", response.getBody());
    }

    @Test
    void aiTimeoutMapsToGatewayTimeoutResponse() {
        ResponseEntity<String> response = exceptionHandler
                .handleAiTimeout(new AiTimeoutException("timed out"));

        assertEquals(HttpStatus.GATEWAY_TIMEOUT, response.getStatusCode());
        assertEquals("AI service timed out, please try again", response.getBody());
    }

    @Test
    void subjectNotFoundMapsToNotFoundResponse() {
        ResponseEntity<String> response = exceptionHandler
                .handleSubjectNotFound(new SubjectNotFoundException("Java"));

        assertEquals(HttpStatus.NOT_FOUND, response.getStatusCode());
        assertEquals("Subject not found: Java", response.getBody());
    }

    @Test
    void subjectAlreadyExistsMapsToConflictResponse() {
        ResponseEntity<String> response = exceptionHandler
                .handleSubjectAlreadyExists(new SubjectAlreadyExistsException("Spring"));

        assertEquals(HttpStatus.CONFLICT, response.getStatusCode());
        assertEquals("A subject named \"Spring\" already exists", response.getBody());
    }
}
