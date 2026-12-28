package com.saksham.Aistudyplatform.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record StudyPlanTextRequest(
        @NotBlank @Size(max = 2000) String freeTimeText,
        @NotBlank @Size(max = 4000) String timetableText) {
}
