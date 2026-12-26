package com.saksham.Aistudyplatform.exception;

public class StudyPlanNotFoundException extends RuntimeException {
    public StudyPlanNotFoundException(Long id) {
        super("Study plan not found: " + id);
    }
}
