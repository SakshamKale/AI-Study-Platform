package com.saksham.Aistudyplatform.exception;

public class MoodleUnavailableException extends RuntimeException {

    public MoodleUnavailableException(String message) {
        super(message);
    }

    public MoodleUnavailableException(String message, Throwable cause) {
        super(message, cause);
    }
}
