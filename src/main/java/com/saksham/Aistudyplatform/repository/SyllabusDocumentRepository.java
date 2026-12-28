package com.saksham.Aistudyplatform.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import com.saksham.Aistudyplatform.entity.SyllabusDocument;

public interface SyllabusDocumentRepository extends JpaRepository<SyllabusDocument, Long> {

    @EntityGraph(attributePaths = "pages")
    Optional<SyllabusDocument> findByIdAndUserEmail(Long id, String email);

    @EntityGraph(attributePaths = "pages")
    List<SyllabusDocument> findByUserEmailOrderByCreatedAtDesc(String email);

    Optional<SyllabusDocument> findByUserEmailAndSourceTypeAndMoodleSiteHostAndMoodleCourseIdAndMoodleModuleIdAndFileName(
            String email,
            String sourceType,
            String moodleSiteHost,
            Long moodleCourseId,
            Long moodleModuleId,
            String fileName);

    @EntityGraph(attributePaths = "pages")
    List<SyllabusDocument> findByUserEmailAndSourceTypeAndMoodleSiteHostAndMoodleCourseIdOrderByFileNameAsc(
            String email,
            String sourceType,
            String moodleSiteHost,
            Long moodleCourseId);

    Optional<SyllabusDocument> findByUserEmailAndSourceTypeAndMoodleTopicIdAndFileName(
            String email,
            String sourceType,
            Long moodleTopicId,
            String fileName);

    List<SyllabusDocument> findByUserEmailAndMoodleTopicIdOrderByFileNameAsc(String email, Long moodleTopicId);
}
