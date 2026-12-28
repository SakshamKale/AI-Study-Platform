package com.saksham.Aistudyplatform.exception;

public class MoodleImportJobNotFoundException extends RuntimeException {

    public MoodleImportJobNotFoundException(Long id) {
        super("Moodle import job was not found: " + id);
    }
}
