package com.saksham.Aistudyplatform.moodle;

public record MoodleCourseSummary(
        long id,
        String shortName,
        String fullName,
        String summary) {
}
