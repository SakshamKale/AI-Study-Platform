package com.saksham.Aistudyplatform.exception;

public class SyllabusNotFoundException extends RuntimeException {

    public SyllabusNotFoundException(Long id) {
        super("Syllabus document not found: " + id);
    }
}
