package com.saksham.Aistudyplatform.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import com.saksham.Aistudyplatform.entity.MoodleTopicLink;

public interface MoodleTopicLinkRepository extends JpaRepository<MoodleTopicLink, Long> {

    Optional<MoodleTopicLink> findByUserEmailAndSiteHostAndMoodleCourseIdAndUnitKey(
            String email,
            String siteHost,
            long moodleCourseId,
            String unitKey);

    @EntityGraph(attributePaths = "topic")
    List<MoodleTopicLink> findByUserEmailAndSiteHostAndMoodleCourseIdOrderByIdAsc(
            String email,
            String siteHost,
            long moodleCourseId);

    void deleteByTopic_IdAndUser_Email(Long topicId, String email);

    @EntityGraph(attributePaths = "topic")
    Optional<MoodleTopicLink> findByTopic_IdAndUser_Email(Long topicId, String email);
}
