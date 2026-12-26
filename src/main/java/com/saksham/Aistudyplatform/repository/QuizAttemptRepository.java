package com.saksham.Aistudyplatform.repository;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import com.saksham.Aistudyplatform.entity.QuizAttempt;

public interface QuizAttemptRepository extends JpaRepository<QuizAttempt, Long> {
    long countByQuizIdAndUserEmail(Long quizId, String email);
    Optional<QuizAttempt> findFirstByQuizIdAndUserEmailOrderBySubmittedAtDesc(Long quizId, String email);
    List<QuizAttempt> findByQuizIdAndUserEmailOrderBySubmittedAtDesc(Long quizId, String email);
    @EntityGraph(attributePaths = {"quiz", "quiz.topic"})
    List<QuizAttempt> findByUserEmailOrderBySubmittedAtDesc(String email);
    void deleteByQuizIdAndUserEmail(Long quizId, String email);
}
