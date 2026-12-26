package com.saksham.Aistudyplatform.dto;

import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public class GeneratedStudyPlanPayload {
    @NotEmpty
    @Size(max = StudyPlanValidationConstants.SESSION_MAX)
    private List<@NotNull @Valid GeneratedStudyPlanSession> sessions;

    public List<GeneratedStudyPlanSession> getSessions() { return sessions; }
    public void setSessions(List<GeneratedStudyPlanSession> sessions) { this.sessions = sessions; }
}
