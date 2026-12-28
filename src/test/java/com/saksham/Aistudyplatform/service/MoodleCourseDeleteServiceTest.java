package com.saksham.Aistudyplatform.service;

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

import com.saksham.Aistudyplatform.entity.MoodleCourse;
import com.saksham.Aistudyplatform.entity.MoodleTopicLink;
import com.saksham.Aistudyplatform.entity.SyllabusDocument;
import com.saksham.Aistudyplatform.entity.Topic;
import com.saksham.Aistudyplatform.exception.MoodleCourseNotFoundException;
import com.saksham.Aistudyplatform.repository.MoodleCourseRepository;
import com.saksham.Aistudyplatform.repository.MoodleTopicLinkRepository;
import com.saksham.Aistudyplatform.repository.SyllabusDocumentRepository;

@ExtendWith(MockitoExtension.class)
class MoodleCourseDeleteServiceTest {

    private static final String EMAIL = "student@example.com";

    @Mock private MoodleCourseRepository moodleCourseRepository;
    @Mock private MoodleTopicLinkRepository moodleTopicLinkRepository;
    @Mock private SyllabusDocumentRepository syllabusDocumentRepository;
    @Mock private TopicService topicService;

    private MoodleCourseDeleteService service;

    @BeforeEach
    void setUp() {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(EMAIL, null, List.of()));
        service = new MoodleCourseDeleteService(
                moodleCourseRepository,
                moodleTopicLinkRepository,
                syllabusDocumentRepository,
                topicService);
    }

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void deletesOwnedCourseTopicsAndDocuments() {
        MoodleCourse course = new MoodleCourse();
        course.setSiteHost("moodle.example.edu");
        course.setMoodleCourseId(12L);
        Topic topic = new Topic();
        ReflectionTestUtils.setField(topic, "id", 21L);
        MoodleTopicLink link = new MoodleTopicLink();
        link.setTopic(topic);
        SyllabusDocument document = new SyllabusDocument();
        when(moodleCourseRepository.findByIdAndUserEmail(4L, EMAIL)).thenReturn(Optional.of(course));
        when(moodleTopicLinkRepository.findByUserEmailAndSiteHostAndMoodleCourseIdOrderByIdAsc(
                EMAIL, "moodle.example.edu", 12L)).thenReturn(List.of(link));
        when(syllabusDocumentRepository
                .findByUserEmailAndSourceTypeAndMoodleSiteHostAndMoodleCourseIdOrderByFileNameAsc(
                        EMAIL, "MOODLE", "moodle.example.edu", 12L))
                .thenReturn(List.of(document));

        service.deleteOwnedCourse(4L);

        verify(topicService).deleteTopic(21L);
        verify(syllabusDocumentRepository).deleteAll(List.of(document));
        verify(moodleCourseRepository).delete(course);
    }

    @Test
    void missingOrForeignCourseIsNotDeleted() {
        when(moodleCourseRepository.findByIdAndUserEmail(99L, EMAIL)).thenReturn(Optional.empty());

        assertThrows(MoodleCourseNotFoundException.class, () -> service.deleteOwnedCourse(99L));
        verify(topicService, never()).deleteTopic(org.mockito.ArgumentMatchers.any());
        verify(moodleCourseRepository, never()).delete(org.mockito.ArgumentMatchers.any());
    }
}
