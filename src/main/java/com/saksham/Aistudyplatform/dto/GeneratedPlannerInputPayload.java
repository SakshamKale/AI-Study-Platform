package com.saksham.Aistudyplatform.dto;

import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public class GeneratedPlannerInputPayload {

    @NotEmpty
    @Size(max = 20)
    private List<@NotNull @Valid GeneratedPlannerExam> exams;

    @NotEmpty
    @Size(max = 21)
    private List<@NotNull @Valid GeneratedPlannerAvailability> weeklyAvailability;

    public List<GeneratedPlannerExam> getExams() {
        return exams;
    }

    public void setExams(List<GeneratedPlannerExam> exams) {
        this.exams = exams;
    }

    public List<GeneratedPlannerAvailability> getWeeklyAvailability() {
        return weeklyAvailability;
    }

    public void setWeeklyAvailability(List<GeneratedPlannerAvailability> weeklyAvailability) {
        this.weeklyAvailability = weeklyAvailability;
    }
}
