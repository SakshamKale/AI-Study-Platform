package com.saksham.Aistudyplatform.exception;

public class SubjectNotFoundException extends RuntimeException {

    public SubjectNotFoundException(String subject) {
        super("Subject not found: " + subject);
    }
}
