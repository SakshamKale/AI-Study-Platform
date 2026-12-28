
package com.saksham.Aistudyplatform.exception;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.multipart.MaxUploadSizeExceededException;

@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(EmailAlreadyRegisteredException.class)
    public ResponseEntity<String> handleEmailAlreadyRegistered(
            EmailAlreadyRegisteredException ex) {

        return ResponseEntity
                .status(HttpStatus.CONFLICT)
                .body(ex.getMessage());
    }

    @ExceptionHandler(InvalidCredentialsException.class)
    public ResponseEntity<String> handleInvalidCredentials(
            InvalidCredentialsException ex) {

        return ResponseEntity
                .status(HttpStatus.UNAUTHORIZED)
                .body(ex.getMessage());
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
public ResponseEntity<String> handleValidationErrors(
        MethodArgumentNotValidException ex) {

    String message = ex.getBindingResult()
            .getFieldErrors()
            .stream()
            .map(error -> error.getDefaultMessage())
            .findFirst()
            .orElse("Invalid input");

    return ResponseEntity.badRequest().body(message);
}

    @ExceptionHandler(TopicNotFoundException.class)
    public ResponseEntity<String> handleTopicNotFound(
            TopicNotFoundException ex) {

        return ResponseEntity
                .status(HttpStatus.NOT_FOUND)
                .body(ex.getMessage());
    }

    @ExceptionHandler(SubjectNotFoundException.class)
    public ResponseEntity<String> handleSubjectNotFound(SubjectNotFoundException ex) {
        return ResponseEntity
                .status(HttpStatus.NOT_FOUND)
                .body(ex.getMessage());
    }

    @ExceptionHandler(SubjectAlreadyExistsException.class)
    public ResponseEntity<String> handleSubjectAlreadyExists(SubjectAlreadyExistsException ex) {
        return ResponseEntity
                .status(HttpStatus.CONFLICT)
                .body(ex.getMessage());
    }

    @ExceptionHandler(NoteNotFoundException.class)
    public ResponseEntity<String> handleNoteNotFound(NoteNotFoundException ex) {

        return ResponseEntity
                .status(HttpStatus.NOT_FOUND)
                .body(ex.getMessage());
    }

    @ExceptionHandler(QuizNotFoundException.class)
    public ResponseEntity<String> handleQuizNotFound(QuizNotFoundException ex) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(ex.getMessage());
    }

    @ExceptionHandler(FlashcardNotFoundException.class)
    public ResponseEntity<String> handleFlashcardNotFound(FlashcardNotFoundException ex) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(ex.getMessage());
    }

    @ExceptionHandler(QuizLockedException.class)
    public ResponseEntity<String> handleQuizLocked(QuizLockedException ex) {
        return ResponseEntity.status(HttpStatus.CONFLICT).body(ex.getMessage());
    }

    @ExceptionHandler(InvalidQuizAttemptException.class)
    public ResponseEntity<String> handleInvalidQuizAttempt(InvalidQuizAttemptException ex) {
        return ResponseEntity.badRequest().body(ex.getMessage());
    }

    @ExceptionHandler(InvalidSyllabusFileException.class)
    public ResponseEntity<String> handleInvalidSyllabusFile(InvalidSyllabusFileException ex) {
        return ResponseEntity
                .status(HttpStatus.BAD_REQUEST)
                .body(ex.getMessage());
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ResponseEntity<String> handleMaxUploadSizeExceeded(MaxUploadSizeExceededException ex) {
        return ResponseEntity
                .status(HttpStatus.CONTENT_TOO_LARGE)
                .body("The uploaded file is too large");
    }

    @ExceptionHandler(SyllabusExtractionException.class)
    public ResponseEntity<String> handleSyllabusExtraction(SyllabusExtractionException ex) {
        return ResponseEntity
                .status(HttpStatus.UNPROCESSABLE_CONTENT)
                .body(ex.getMessage());
    }

    @ExceptionHandler(SyllabusNotFoundException.class)
    public ResponseEntity<String> handleSyllabusNotFound(SyllabusNotFoundException ex) {
        return ResponseEntity
                .status(HttpStatus.NOT_FOUND)
                .body(ex.getMessage());
    }

    @ExceptionHandler(AiGenerationException.class)
    public ResponseEntity<String> handleAiGeneration(AiGenerationException ex) {
        return ResponseEntity
                .status(HttpStatus.BAD_GATEWAY)
                .body("AI request failed, please try again");
    }

    @ExceptionHandler(AiRateLimitException.class)
    public ResponseEntity<String> handleAiRateLimit(AiRateLimitException ex) {
        return ResponseEntity
                .status(HttpStatus.SERVICE_UNAVAILABLE)
                .body("AI service is busy, please try again in a moment");
    }

    @ExceptionHandler(AiTimeoutException.class)
    public ResponseEntity<String> handleAiTimeout(AiTimeoutException ex) {
        return ResponseEntity
                .status(HttpStatus.GATEWAY_TIMEOUT)
                .body("AI service timed out, please try again");
    }

    @ExceptionHandler(StudyPlanPrerequisiteException.class)
    public ResponseEntity<String> handleStudyPlanPrerequisite(StudyPlanPrerequisiteException ex) {
        return ResponseEntity.badRequest().body(ex.getMessage());
    }

    @ExceptionHandler(InvalidStudyPlanException.class)
    public ResponseEntity<String> handleInvalidStudyPlan(InvalidStudyPlanException ex) {
        return ResponseEntity.badRequest().body(ex.getMessage());
    }

    @ExceptionHandler(UnreadableTimetableImageException.class)
    public ResponseEntity<String> handleUnreadableTimetableImage(UnreadableTimetableImageException ex) {
        return ResponseEntity.status(HttpStatus.UNPROCESSABLE_CONTENT).body(ex.getMessage());
    }

    @ExceptionHandler(StudyPlanNotFoundException.class)
    public ResponseEntity<String> handleStudyPlanNotFound(StudyPlanNotFoundException ex) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(ex.getMessage());
    }

    @ExceptionHandler(StudyPlanOwnerNotFoundException.class)
    public ResponseEntity<String> handleStudyPlanOwnerNotFound(StudyPlanOwnerNotFoundException ex) {
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(ex.getMessage());
    }

    @ExceptionHandler(InvalidMoodleConnectionException.class)
    public ResponseEntity<String> handleInvalidMoodleConnection(InvalidMoodleConnectionException ex) {
        return ResponseEntity.badRequest().body(ex.getMessage());
    }

    @ExceptionHandler(MoodleUnavailableException.class)
    public ResponseEntity<String> handleMoodleUnavailable(MoodleUnavailableException ex) {
        return ResponseEntity.status(HttpStatus.BAD_GATEWAY).body("Moodle could not be reached");
    }

    @ExceptionHandler(MoodleImportJobNotFoundException.class)
    public ResponseEntity<String> handleMoodleImportJobNotFound(MoodleImportJobNotFoundException ex) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(ex.getMessage());
    }

    @ExceptionHandler(MoodleImportAlreadyRunningException.class)
    public ResponseEntity<String> handleMoodleImportAlreadyRunning(MoodleImportAlreadyRunningException ex) {
        return ResponseEntity.status(HttpStatus.CONFLICT).body(ex.getMessage());
    }

    @ExceptionHandler(MoodleCourseNotFoundException.class)
    public ResponseEntity<String> handleMoodleCourseNotFound(MoodleCourseNotFoundException ex) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(ex.getMessage());
    }
}
