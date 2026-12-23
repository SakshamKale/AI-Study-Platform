package com.saksham.Aistudyplatform.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.saksham.Aistudyplatform.entity.Note;

public interface NoteRepository extends JpaRepository<Note, Long> {

    List<Note> findByTopicIdAndUserEmailOrderByUpdatedAtDesc(Long topicId, String email);

    Optional<Note> findByIdAndUserEmail(Long id, String email);

    Optional<Note> findFirstByTopicIdAndUserEmailOrderByUpdatedAtDesc(Long topicId, String email);

    void deleteByTopicIdAndUserEmail(Long topicId, String email);
}
