package com.saksham.Aistudyplatform.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import com.saksham.Aistudyplatform.entity.MoodleCourse;

public interface MoodleCourseRepository extends JpaRepository<MoodleCourse, Long> {

    Optional<MoodleCourse> findByUserEmailAndSiteHostAndMoodleCourseId(
            String email,
            String siteHost,
            long moodleCourseId);

    @EntityGraph(attributePaths = {"sections", "sections.modules"})
    List<MoodleCourse> findByUserEmailOrderBySubjectNameAsc(String email);
}
