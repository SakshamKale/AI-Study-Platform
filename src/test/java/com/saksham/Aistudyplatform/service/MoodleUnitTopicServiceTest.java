package com.saksham.Aistudyplatform.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.util.ReflectionTestUtils;

import com.saksham.Aistudyplatform.dto.MoodleUnitTopicResponse;
import com.saksham.Aistudyplatform.entity.AppUser;
import com.saksham.Aistudyplatform.entity.MoodleTopicLink;
import com.saksham.Aistudyplatform.entity.Topic;
import com.saksham.Aistudyplatform.moodle.SyllabusUnitExtractor.SyllabusUnit;
import com.saksham.Aistudyplatform.repository.AppUserRepository;
import com.saksham.Aistudyplatform.repository.MoodleTopicLinkRepository;
import com.saksham.Aistudyplatform.repository.TopicRepository;

@ExtendWith(MockitoExtension.class)
class MoodleUnitTopicServiceTest {

    private static final String EMAIL = "student@example.com";

    @Mock
    private MoodleTopicLinkRepository moodleTopicLinkRepository;

    @Mock
    private TopicRepository topicRepository;

    @Mock
    private AppUserRepository appUserRepository;

    private MoodleUnitTopicService service;

    @BeforeEach
    void setUp() {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(EMAIL, null, List.of()));
        service = new MoodleUnitTopicService(moodleTopicLinkRepository, topicRepository, appUserRepository);
    }

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void createsUnitTopicsUnderTheCourseSubject() {
        AppUser user = new AppUser();
        user.setEmail(EMAIL);
        when(appUserRepository.findByEmail(EMAIL)).thenReturn(Optional.of(user));
        when(moodleTopicLinkRepository.findByUserEmailAndSiteHostAndMoodleCourseIdAndUnitKey(
                EMAIL, "moodle.example.edu", 12, "unit:1")).thenReturn(Optional.empty());
        when(topicRepository.save(any(Topic.class))).thenAnswer(invocation -> invocation.getArgument(0));

        List<String> names = service.saveUnits(
                "moodle.example.edu",
                12,
                "Java Programming",
                List.of(new SyllabusUnit("unit:1", "Introduction")));

        assertEquals(List.of("Introduction"), names);
        ArgumentCaptor<Topic> topicCaptor = ArgumentCaptor.forClass(Topic.class);
        verify(topicRepository).save(topicCaptor.capture());
        assertEquals("Java Programming", topicCaptor.getValue().getSubject());
        assertEquals("Introduction", topicCaptor.getValue().getTopic());
        assertEquals(user, topicCaptor.getValue().getUser());
        verify(moodleTopicLinkRepository).findByUserEmailAndSiteHostAndMoodleCourseIdAndUnitKey(
                EMAIL, "moodle.example.edu", 12, "unit:1");
    }

    @Test
    void repeatImportUpdatesTheExistingUnitTopic() {
        AppUser user = new AppUser();
        user.setEmail(EMAIL);
        Topic existing = new Topic();
        existing.setSubject("Old subject");
        existing.setTopic("Old title");
        existing.setUser(user);
        MoodleTopicLink link = new MoodleTopicLink();
        link.setTopic(existing);
        link.setUser(user);
        when(appUserRepository.findByEmail(EMAIL)).thenReturn(Optional.of(user));
        when(moodleTopicLinkRepository.findByUserEmailAndSiteHostAndMoodleCourseIdAndUnitKey(
                EMAIL, "moodle.example.edu", 12, "unit:1")).thenReturn(Optional.of(link));
        when(topicRepository.save(existing)).thenReturn(existing);

        service.saveUnits(
                "moodle.example.edu",
                12,
                "Java Programming",
                List.of(new SyllabusUnit("unit:1", "Introduction")));

        assertEquals("Java Programming", existing.getSubject());
        assertEquals("Introduction", existing.getTopic());
        verify(topicRepository).save(existing);
    }

    @Test
    void listsOnlyTheAuthenticatedUsersUnitTopics() {
        Topic topic = new Topic();
        ReflectionTestUtils.setField(topic, "id", 21L);
        topic.setTopic("Introduction");
        MoodleTopicLink link = new MoodleTopicLink();
        link.setTopic(topic);
        when(moodleTopicLinkRepository.findByUserEmailAndSiteHostAndMoodleCourseIdOrderByIdAsc(
                EMAIL, "moodle.example.edu", 12)).thenReturn(List.of(link));

        assertEquals(List.of(new MoodleUnitTopicResponse(21L, "Introduction")),
                service.listUnits("moodle.example.edu", 12));
        verify(moodleTopicLinkRepository, never())
                .findByUserEmailAndSiteHostAndMoodleCourseIdOrderByIdAsc(
                        "other@example.com", "moodle.example.edu", 12);
    }
}
