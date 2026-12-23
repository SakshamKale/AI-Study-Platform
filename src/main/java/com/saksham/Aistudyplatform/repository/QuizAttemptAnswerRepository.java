package com.saksham.Aistudyplatform.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import com.saksham.Aistudyplatform.entity.QuizAttemptAnswer;

public interface QuizAttemptAnswerRepository extends JpaRepository<QuizAttemptAnswer, Long> {
    void deleteByAttemptQuizId(Long quizId);
}
