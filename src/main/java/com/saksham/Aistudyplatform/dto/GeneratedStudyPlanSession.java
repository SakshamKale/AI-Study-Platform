package com.saksham.Aistudyplatform.dto;

import java.time.LocalDate;
import java.time.LocalTime;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public class GeneratedStudyPlanSession {
    @NotNull
    private LocalDate studyDate;

    @NotNull
    private LocalTime startTime;

    @NotNull
    private LocalTime endTime;

    @NotBlank
    @Size(max = StudyPlanValidationConstants.SUBJECT_MAX)
    private String subject;

    @NotBlank
    @Size(max = StudyPlanValidationConstants.TOPIC_MAX)
    private String topic;

    @NotBlank
    @Size(max = StudyPlanValidationConstants.GOAL_MAX)
    private String goal;

    public LocalDate getStudyDate() { return studyDate; }
    public void setStudyDate(LocalDate studyDate) { this.studyDate = studyDate; }
    public LocalTime getStartTime() { return startTime; }
    public void setStartTime(LocalTime startTime) { this.startTime = startTime; }
    public LocalTime getEndTime() { return endTime; }
    public void setEndTime(LocalTime endTime) { this.endTime = endTime; }
    public String getSubject() { return subject; }
    public void setSubject(String subject) { this.subject = subject; }
    public String getTopic() { return topic; }
    public void setTopic(String topic) { this.topic = topic; }
    public String getGoal() { return goal; }
    public void setGoal(String goal) { this.goal = goal; }
}
