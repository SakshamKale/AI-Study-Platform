package com.saksham.Aistudyplatform.exception;

public class StudyPlanOwnerNotFoundException extends RuntimeException {
    public StudyPlanOwnerNotFoundException() {
        super("Authenticated study plan owner was not found");
    }
}
