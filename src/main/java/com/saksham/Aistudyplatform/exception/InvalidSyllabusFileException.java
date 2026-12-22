package com.saksham.Aistudyplatform.exception;

public class InvalidSyllabusFileException extends RuntimeException {

    public InvalidSyllabusFileException(String message) {
        super(message);
    }

    public InvalidSyllabusFileException(String message, Throwable cause) {
        super(message, cause);
    }
}
