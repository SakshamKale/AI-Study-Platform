package com.saksham.Aistudyplatform.exception;

public class SubjectAlreadyExistsException extends RuntimeException {

    public SubjectAlreadyExistsException(String subject) {
        super("A subject named \"" + subject + "\" already exists");
    }
}
