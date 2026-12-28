package com.saksham.Aistudyplatform.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.saksham.Aistudyplatform.entity.MoodleCourse;

public interface MoodleCourseRepository extends JpaRepository<MoodleCourse, Long> {

    Optional<MoodleCourse> findByUserEmailAndSiteHostAndMoodleCourseId(
            String email,
            String siteHost,
            long moodleCourseId);

    @EntityGraph(attributePaths = "sections")
    Optional<MoodleCourse> findByIdAndUserEmail(Long id, String email);

    @EntityGraph(attributePaths = "sections")
    @Query("""
            select course
            from MoodleCourse course
            where course.user.email = :email
              and course.siteHost = :siteHost
              and course.moodleCourseId = :moodleCourseId
            """)
    Optional<MoodleCourse> findOwnedCourseWithSections(
            @Param("email") String email,
            @Param("siteHost") String siteHost,
            @Param("moodleCourseId") long moodleCourseId);

    @EntityGraph(attributePaths = "sections")
    List<MoodleCourse> findByUserEmailOrderBySubjectNameAsc(String email);
}
