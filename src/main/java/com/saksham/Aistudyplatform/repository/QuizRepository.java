package com.saksham.Aistudyplatform.repository;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import com.saksham.Aistudyplatform.entity.Quiz;

public interface QuizRepository extends JpaRepository<Quiz, Long> {
    List<Quiz> findByTopicIdAndUserEmailOrderByCreatedAtDesc(Long topicId, String email);
    List<Quiz> findByTopicIdAndUserEmail(Long topicId, String email);
    Optional<Quiz> findByIdAndUserEmail(Long id, String email);
    void deleteByIdAndUserEmail(Long id, String email);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("update Quiz quiz set quiz.sourceNote = null where quiz.sourceNote.id = :noteId")
    void clearSourceNoteReference(@Param("noteId") Long noteId);
}
