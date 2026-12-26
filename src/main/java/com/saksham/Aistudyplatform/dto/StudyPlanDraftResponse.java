package com.saksham.Aistudyplatform.dto;

import java.time.LocalDate;
import java.util.List;

public record StudyPlanDraftResponse(LocalDate examDate, List<StudyPlanSessionData> sessions) {
}
