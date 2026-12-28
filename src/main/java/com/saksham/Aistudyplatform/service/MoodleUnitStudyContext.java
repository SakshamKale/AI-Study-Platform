package com.saksham.Aistudyplatform.service;

public record MoodleUnitStudyContext(
        long topicId,
        String subject,
        String unitName,
        String siteHost,
        long moodleCourseId,
        String syllabusText) {
}
