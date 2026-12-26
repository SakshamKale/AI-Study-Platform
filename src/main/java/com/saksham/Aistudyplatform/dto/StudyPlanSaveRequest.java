package com.saksham.Aistudyplatform.dto;

import java.time.LocalDate;
import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Future;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record StudyPlanSaveRequest(
        @NotNull @Future LocalDate examDate,
        @NotEmpty @Size(max = StudyPlanValidationConstants.SESSION_MAX)
        List<@NotNull @Valid StudyPlanSessionData> sessions) {
}
