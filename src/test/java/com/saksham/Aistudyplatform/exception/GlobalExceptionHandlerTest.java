package com.saksham.Aistudyplatform.exception;

import static org.junit.jupiter.api.Assertions.assertEquals;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.multipart.MaxUploadSizeExceededException;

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
        assertEquals("AI request failed, please try again", response.getBody());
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
    void studyPlanPrerequisiteMapsToBadRequestResponse() {
        ResponseEntity<String> response = exceptionHandler.handleStudyPlanPrerequisite(
                new StudyPlanPrerequisiteException("Add at least one topic first"));

        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
        assertEquals("Add at least one topic first", response.getBody());
    }

    @Test
    void invalidStudyPlanMapsToBadRequestResponse() {
        ResponseEntity<String> response = exceptionHandler
                .handleInvalidStudyPlan(new InvalidStudyPlanException("Sessions cannot overlap"));

        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
        assertEquals("Sessions cannot overlap", response.getBody());
    }

    @Test
    void missingStudyPlanMapsToNotFoundResponse() {
        ResponseEntity<String> response = exceptionHandler.handleStudyPlanNotFound(new StudyPlanNotFoundException(8L));

        assertEquals(HttpStatus.NOT_FOUND, response.getStatusCode());
        assertEquals("Study plan not found: 8", response.getBody());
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

    @Test
    void quizNotFoundMapsToNotFoundResponse() {
        ResponseEntity<String> response = exceptionHandler.handleQuizNotFound(new QuizNotFoundException(7L));
        assertEquals(HttpStatus.NOT_FOUND, response.getStatusCode());
    }

    @Test
    void flashcardNotFoundMapsToNotFoundResponse() {
        ResponseEntity<String> response = exceptionHandler
                .handleFlashcardNotFound(new FlashcardNotFoundException(8L));
        assertEquals(HttpStatus.NOT_FOUND, response.getStatusCode());
        assertEquals("Flashcard not found: 8", response.getBody());
    }

    @Test
    void quizLockedMapsToConflictResponse() {
        ResponseEntity<String> response = exceptionHandler.handleQuizLocked(new QuizLockedException());
        assertEquals(HttpStatus.CONFLICT, response.getStatusCode());
    }

    @Test
    void invalidQuizAttemptMapsToBadRequestResponse() {
        ResponseEntity<String> response = exceptionHandler.handleInvalidQuizAttempt(
                new InvalidQuizAttemptException("Answer every question"));
        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
    }

    @Test
    void invalidSyllabusFileMapsToBadRequestResponse() {
        ResponseEntity<String> response = exceptionHandler
                .handleInvalidSyllabusFile(new InvalidSyllabusFileException("Invalid PDF"));

        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
        assertEquals("Invalid PDF", response.getBody());
    }

    @Test
    void oversizedUploadMapsToContentTooLargeResponse() {
        ResponseEntity<String> response = exceptionHandler
                .handleMaxUploadSizeExceeded(new MaxUploadSizeExceededException(10));

        assertEquals(HttpStatus.CONTENT_TOO_LARGE, response.getStatusCode());
        assertEquals("The uploaded file is too large", response.getBody());
    }

    @Test
    void unreadableTimetableImageMapsToUnprocessableContentResponse() {
        ResponseEntity<String> response = exceptionHandler
                .handleUnreadableTimetableImage(new UnreadableTimetableImageException("The timetable image could not be read"));

        assertEquals(HttpStatus.UNPROCESSABLE_CONTENT, response.getStatusCode());
        assertEquals("The timetable image could not be read", response.getBody());
    }

    @Test
    void syllabusExtractionMapsToUnprocessableContentResponse() {
        ResponseEntity<String> response = exceptionHandler
                .handleSyllabusExtraction(new SyllabusExtractionException("No selectable text"));

        assertEquals(HttpStatus.UNPROCESSABLE_CONTENT, response.getStatusCode());
        assertEquals("No selectable text", response.getBody());
    }

    @Test
    void syllabusNotFoundMapsToNotFoundResponse() {
        ResponseEntity<String> response = exceptionHandler
                .handleSyllabusNotFound(new SyllabusNotFoundException(99L));

        assertEquals(HttpStatus.NOT_FOUND, response.getStatusCode());
        assertEquals("Syllabus document not found: 99", response.getBody());
    }
}
