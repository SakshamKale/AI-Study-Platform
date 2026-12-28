package com.saksham.Aistudyplatform.dto;

import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record StudyPlanDetailsRequest(
        @NotEmpty @Size(max = 20) List<@NotNull @Valid GeneratedPlannerExam> exams,
        @NotEmpty @Size(max = 21) List<@NotNull @Valid GeneratedPlannerAvailability> weeklyAvailability) {
}
