package com.saksham.Aistudyplatform.dto;

import java.time.LocalDate;
import java.time.LocalTime;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record StudyPlanSessionData(
        @NotNull LocalDate studyDate,
        @NotNull LocalTime startTime,
        @NotNull LocalTime endTime,
        @NotBlank @Size(max = 200) String topicName,
        @NotBlank @Size(max = StudyPlanValidationConstants.GOAL_MAX) String goal) {

    @AssertTrue(message = "Session end time must be after start time")
    public boolean isTimeRangeValid() {
        return startTime == null || endTime == null || endTime.isAfter(startTime);
    }
}
