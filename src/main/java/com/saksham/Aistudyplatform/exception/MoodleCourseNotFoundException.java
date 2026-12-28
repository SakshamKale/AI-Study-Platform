package com.saksham.Aistudyplatform.exception;

public class MoodleCourseNotFoundException extends RuntimeException {

    public MoodleCourseNotFoundException(Long id) {
        super("Moodle course was not found: " + id);
    }
}
