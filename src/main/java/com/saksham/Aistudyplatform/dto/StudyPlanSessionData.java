package com.saksham.Aistudyplatform.dto;

import java.time.LocalDate;
import java.time.LocalTime;

public record StudyPlanSessionData(
        LocalDate studyDate,
        LocalTime startTime,
        LocalTime endTime,
        String topicName,
        String goal) {
}
