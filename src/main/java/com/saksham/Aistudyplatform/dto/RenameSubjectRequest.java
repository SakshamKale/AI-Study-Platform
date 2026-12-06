package com.saksham.Aistudyplatform.dto;

import jakarta.validation.constraints.NotBlank;

public class RenameSubjectRequest {

    @NotBlank(message = "Current subject is required")
    private String currentSubject;

    @NotBlank(message = "New subject is required")
    private String newSubject;

    public String getCurrentSubject() {
        return currentSubject;
    }

    public void setCurrentSubject(String currentSubject) {
        this.currentSubject = currentSubject;
    }

    public String getNewSubject() {
        return newSubject;
    }

    public void setNewSubject(String newSubject) {
        this.newSubject = newSubject;
    }
}
