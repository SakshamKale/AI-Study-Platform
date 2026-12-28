package com.saksham.Aistudyplatform.dto;

public record MoodleAvailableCourseResponse(
        long moodleCourseId,
        String fullName,
        String shortName) {
}
