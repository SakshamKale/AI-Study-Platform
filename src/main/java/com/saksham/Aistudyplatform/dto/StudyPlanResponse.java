package com.saksham.Aistudyplatform.dto;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public record StudyPlanResponse(
        Long id,
        LocalDate examDate,
        Instant createdAt,
        List<StudyPlanSessionData> sessions) {
}
