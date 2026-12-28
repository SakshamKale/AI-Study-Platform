package com.saksham.Aistudyplatform.service;

import java.util.List;
import java.util.Locale;

import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.saksham.Aistudyplatform.entity.MoodleCourse;
import com.saksham.Aistudyplatform.entity.MoodleModule;
import com.saksham.Aistudyplatform.entity.MoodleSection;
import com.saksham.Aistudyplatform.entity.MoodleTopicLink;
import com.saksham.Aistudyplatform.entity.SyllabusDocument;
import com.saksham.Aistudyplatform.entity.SyllabusPage;
import com.saksham.Aistudyplatform.exception.TopicNotFoundException;
import com.saksham.Aistudyplatform.repository.MoodleCourseRepository;
import com.saksham.Aistudyplatform.repository.MoodleTopicLinkRepository;
import com.saksham.Aistudyplatform.repository.SyllabusDocumentRepository;

@Service
public class MoodleUnitStudyContextStore {

    private static final int MAX_SYLLABUS_CHARACTERS = 20000;

    private final MoodleTopicLinkRepository moodleTopicLinkRepository;
    private final MoodleCourseRepository moodleCourseRepository;
    private final SyllabusDocumentRepository syllabusDocumentRepository;

    public MoodleUnitStudyContextStore(
            MoodleTopicLinkRepository moodleTopicLinkRepository,
            MoodleCourseRepository moodleCourseRepository,
            SyllabusDocumentRepository syllabusDocumentRepository) {
        this.moodleTopicLinkRepository = moodleTopicLinkRepository;
        this.moodleCourseRepository = moodleCourseRepository;
        this.syllabusDocumentRepository = syllabusDocumentRepository;
    }

    @Transactional(readOnly = true)
    public MoodleUnitStudyContext loadOwnedUnit(long topicId) {
        String email = SecurityContextHolder.getContext().getAuthentication().getName();
        MoodleTopicLink link = moodleTopicLinkRepository.findByTopic_IdAndUser_Email(topicId, email)
                .orElseThrow(() -> new TopicNotFoundException(topicId));
        return new MoodleUnitStudyContext(
                link.getTopic().getId(),
                link.getTopic().getSubject(),
                link.getTopic().getTopic(),
                link.getSiteHost(),
                link.getMoodleCourseId(),
                syllabusText(email, link.getSiteHost(), link.getMoodleCourseId()));
    }

    private String syllabusText(String email, String siteHost, long moodleCourseId) {
        StringBuilder text = new StringBuilder();
        List<SyllabusDocument> documents = syllabusDocumentRepository
                .findByUserEmailAndSourceTypeAndMoodleSiteHostAndMoodleCourseIdOrderByFileNameAsc(
                        email, "MOODLE", siteHost, moodleCourseId);
        for (SyllabusDocument document : documents) {
            if (!"SYLLABUS".equals(document.getFileRole())) {
                continue;
            }
            for (SyllabusPage page : document.getPages()) {
                append(text, page.getText());
            }
        }
        moodleCourseRepository.findOwnedCourseWithSections(email, siteHost, moodleCourseId)
                .ifPresent(course -> appendCourseSyllabus(text, course));
        return text.toString();
    }

    private void appendCourseSyllabus(StringBuilder text, MoodleCourse course) {
        for (MoodleSection section : course.getSections()) {
            if (containsSyllabus(section.getName())) {
                append(text, section.getSummary());
            }
            for (MoodleModule module : section.getModules()) {
                if (containsSyllabus(module.getName()) || containsSyllabus(section.getName())) {
                    append(text, module.getDescription());
                }
            }
        }
    }

    private void append(StringBuilder text, String value) {
        if (value == null || value.isBlank() || text.length() >= MAX_SYLLABUS_CHARACTERS) {
            return;
        }
        if (!text.isEmpty()) {
            text.append('\n');
        }
        int remaining = MAX_SYLLABUS_CHARACTERS - text.length();
        text.append(value.length() <= remaining ? value : value.substring(0, remaining));
    }

    private boolean containsSyllabus(String value) {
        return value != null && value.toLowerCase(Locale.ROOT).contains("syllabus");
    }
}
