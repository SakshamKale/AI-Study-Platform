package com.saksham.Aistudyplatform.repository;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import com.saksham.Aistudyplatform.entity.QuizAttempt;

public interface QuizAttemptRepository extends JpaRepository<QuizAttempt, Long> {
    long countByQuizIdAndUserEmail(Long quizId, String email);
    Optional<QuizAttempt> findFirstByQuizIdAndUserEmailOrderBySubmittedAtDesc(Long quizId, String email);
    List<QuizAttempt> findByQuizIdAndUserEmailOrderBySubmittedAtDesc(Long quizId, String email);
    void deleteByQuizIdAndUserEmail(Long quizId, String email);
}
