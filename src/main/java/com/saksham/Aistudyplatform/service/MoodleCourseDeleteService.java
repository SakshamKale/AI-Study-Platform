package com.saksham.Aistudyplatform.service;

import java.util.List;

import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.saksham.Aistudyplatform.entity.MoodleCourse;
import com.saksham.Aistudyplatform.entity.MoodleTopicLink;
import com.saksham.Aistudyplatform.entity.SyllabusDocument;
import com.saksham.Aistudyplatform.exception.MoodleCourseNotFoundException;
import com.saksham.Aistudyplatform.repository.MoodleCourseRepository;
import com.saksham.Aistudyplatform.repository.MoodleTopicLinkRepository;
import com.saksham.Aistudyplatform.repository.SyllabusDocumentRepository;

@Service
public class MoodleCourseDeleteService {

    private final MoodleCourseRepository moodleCourseRepository;
    private final MoodleTopicLinkRepository moodleTopicLinkRepository;
    private final SyllabusDocumentRepository syllabusDocumentRepository;
    private final TopicService topicService;

    public MoodleCourseDeleteService(
            MoodleCourseRepository moodleCourseRepository,
            MoodleTopicLinkRepository moodleTopicLinkRepository,
            SyllabusDocumentRepository syllabusDocumentRepository,
            TopicService topicService) {
        this.moodleCourseRepository = moodleCourseRepository;
        this.moodleTopicLinkRepository = moodleTopicLinkRepository;
        this.syllabusDocumentRepository = syllabusDocumentRepository;
        this.topicService = topicService;
    }

    @Transactional
    public void deleteOwnedCourse(long courseId) {
        String email = SecurityContextHolder.getContext().getAuthentication().getName();
        MoodleCourse course = moodleCourseRepository.findByIdAndUserEmail(courseId, email)
                .orElseThrow(() -> new MoodleCourseNotFoundException(courseId));
        List<MoodleTopicLink> links = moodleTopicLinkRepository
                .findByUserEmailAndSiteHostAndMoodleCourseIdOrderByIdAsc(
                        email, course.getSiteHost(), course.getMoodleCourseId());
        for (MoodleTopicLink link : links) {
            if (link.getTopic() != null) {
                topicService.deleteTopic(link.getTopic().getId());
            }
        }
        List<SyllabusDocument> documents = syllabusDocumentRepository
                .findByUserEmailAndSourceTypeAndMoodleSiteHostAndMoodleCourseIdOrderByFileNameAsc(
                        email, "MOODLE", course.getSiteHost(), course.getMoodleCourseId());
        syllabusDocumentRepository.deleteAll(documents);
        moodleCourseRepository.delete(course);
    }
}
