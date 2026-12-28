package com.saksham.Aistudyplatform.service;

import java.util.ArrayList;
import java.util.List;

import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.saksham.Aistudyplatform.dto.MoodleUnitTopicResponse;
import com.saksham.Aistudyplatform.entity.AppUser;
import com.saksham.Aistudyplatform.entity.MoodleTopicLink;
import com.saksham.Aistudyplatform.entity.Topic;
import com.saksham.Aistudyplatform.moodle.SyllabusUnitExtractor.SyllabusUnit;
import com.saksham.Aistudyplatform.repository.AppUserRepository;
import com.saksham.Aistudyplatform.repository.MoodleTopicLinkRepository;
import com.saksham.Aistudyplatform.repository.TopicRepository;

@Service
public class MoodleUnitTopicService {

    private final MoodleTopicLinkRepository moodleTopicLinkRepository;
    private final TopicRepository topicRepository;
    private final AppUserRepository appUserRepository;

    public MoodleUnitTopicService(
            MoodleTopicLinkRepository moodleTopicLinkRepository,
            TopicRepository topicRepository,
            AppUserRepository appUserRepository) {
        this.moodleTopicLinkRepository = moodleTopicLinkRepository;
        this.topicRepository = topicRepository;
        this.appUserRepository = appUserRepository;
    }

    @Transactional
    public List<String> saveUnits(String siteHost, long moodleCourseId, String subjectName, List<SyllabusUnit> units) {
        String email = currentEmail();
        AppUser user = appUserRepository.findByEmail(email)
                .orElseThrow(() -> new IllegalStateException("Authenticated user not found"));
        List<String> names = new ArrayList<>();
        for (SyllabusUnit unit : units) {
            MoodleTopicLink link = moodleTopicLinkRepository
                    .findByUserEmailAndSiteHostAndMoodleCourseIdAndUnitKey(
                            email, siteHost, moodleCourseId, unit.key())
                    .orElseGet(MoodleTopicLink::new);
            Topic topic = link.getTopic() == null ? new Topic() : link.getTopic();
            topic.setUser(user);
            topic.setSubject(subjectName);
            topic.setTopic(unit.name());
            topic = topicRepository.save(topic);
            link.setUser(user);
            link.setTopic(topic);
            link.setSiteHost(siteHost);
            link.setMoodleCourseId(moodleCourseId);
            link.setUnitKey(unit.key());
            moodleTopicLinkRepository.save(link);
            names.add(unit.name());
        }
        return List.copyOf(names);
    }

    @Transactional(readOnly = true)
    public List<MoodleUnitTopicResponse> listUnits(String siteHost, long moodleCourseId) {
        return moodleTopicLinkRepository
                .findByUserEmailAndSiteHostAndMoodleCourseIdOrderByIdAsc(
                        currentEmail(), siteHost, moodleCourseId)
                .stream()
                .map(link -> new MoodleUnitTopicResponse(link.getTopic().getId(), link.getTopic().getTopic()))
                .toList();
    }

    private String currentEmail() {
        return SecurityContextHolder.getContext().getAuthentication().getName();
    }
}
