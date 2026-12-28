package com.saksham.Aistudyplatform.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.util.ReflectionTestUtils;

import com.saksham.Aistudyplatform.entity.MoodleTopicLink;
import com.saksham.Aistudyplatform.entity.SyllabusDocument;
import com.saksham.Aistudyplatform.entity.SyllabusPage;
import com.saksham.Aistudyplatform.entity.Topic;
import com.saksham.Aistudyplatform.exception.TopicNotFoundException;
import com.saksham.Aistudyplatform.repository.MoodleCourseRepository;
import com.saksham.Aistudyplatform.repository.MoodleTopicLinkRepository;
import com.saksham.Aistudyplatform.repository.SyllabusDocumentRepository;

@ExtendWith(MockitoExtension.class)
class MoodleUnitStudyContextStoreTest {

    private static final String EMAIL = "student@example.com";

    @Mock private MoodleTopicLinkRepository moodleTopicLinkRepository;
    @Mock private MoodleCourseRepository moodleCourseRepository;
    @Mock private SyllabusDocumentRepository syllabusDocumentRepository;

    private MoodleUnitStudyContextStore store;

    @BeforeEach
    void setUp() {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(EMAIL, null, List.of()));
        store = new MoodleUnitStudyContextStore(
                moodleTopicLinkRepository, moodleCourseRepository, syllabusDocumentRepository);
    }

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void loadsSyllabusTextForTheOwnedUnitAndIgnoresReferenceFiles() {
        Topic topic = new Topic();
        ReflectionTestUtils.setField(topic, "id", 21L);
        topic.setSubject("Java Programming");
        topic.setTopic("Introduction");
        MoodleTopicLink link = new MoodleTopicLink();
        link.setTopic(topic);
        link.setSiteHost("moodle.example.edu");
        link.setMoodleCourseId(12L);
        when(moodleTopicLinkRepository.findByTopic_IdAndUser_Email(21L, EMAIL)).thenReturn(Optional.of(link));

        SyllabusDocument syllabus = document("SYLLABUS", "Unit 1: Introduction\narrays");
        SyllabusDocument reference = document("REFERENCE", "Reference lecture notes about arrays");
        when(syllabusDocumentRepository.findByUserEmailAndSourceTypeAndMoodleSiteHostAndMoodleCourseIdOrderByFileNameAsc(
                EMAIL, "MOODLE", "moodle.example.edu", 12L)).thenReturn(List.of(syllabus, reference));
        when(moodleCourseRepository.findOwnedCourseWithSections(EMAIL, "moodle.example.edu", 12L))
                .thenReturn(Optional.empty());

        MoodleUnitStudyContext context = store.loadOwnedUnit(21L);

        assertEquals("Introduction", context.unitName());
        assertEquals("Unit 1: Introduction\narrays", context.syllabusText());
        assertFalse(context.syllabusText().contains("Reference lecture notes"));
        verify(moodleTopicLinkRepository, never()).findByTopic_IdAndUser_Email(21L, "other@example.com");
    }

    @Test
    void missingUnitForThisUserIsNotFound() {
        when(moodleTopicLinkRepository.findByTopic_IdAndUser_Email(99L, EMAIL)).thenReturn(Optional.empty());

        assertThrows(TopicNotFoundException.class, () -> store.loadOwnedUnit(99L));
    }

    private SyllabusDocument document(String role, String text) {
        SyllabusDocument document = new SyllabusDocument();
        document.setFileRole(role);
        SyllabusPage page = new SyllabusPage();
        page.setText(text);
        document.addPage(page);
        return document;
    }
}
