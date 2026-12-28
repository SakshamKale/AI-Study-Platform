package com.saksham.Aistudyplatform.dto;

import java.time.LocalDate;
import java.util.List;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public class GeneratedPlannerExam {

    @NotBlank
    @Size(max = StudyPlanValidationConstants.SUBJECT_MAX)
    private String subject;

    @NotNull
    private LocalDate examDate;

    @NotEmpty
    @Size(max = 40)
    private List<@NotBlank @Size(max = StudyPlanValidationConstants.TOPIC_MAX) String> units;

    public String getSubject() {
        return subject;
    }

    public void setSubject(String subject) {
        this.subject = subject;
    }

    public LocalDate getExamDate() {
        return examDate;
    }

    public void setExamDate(LocalDate examDate) {
        this.examDate = examDate;
    }

    public List<String> getUnits() {
        return units;
    }

    public void setUnits(List<String> units) {
        this.units = units;
    }
}
