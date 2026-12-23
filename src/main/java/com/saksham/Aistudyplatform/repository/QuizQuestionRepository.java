package com.saksham.Aistudyplatform.repository;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import com.saksham.Aistudyplatform.entity.QuizQuestion;

public interface QuizQuestionRepository extends JpaRepository<QuizQuestion, Long> {
    List<QuizQuestion> findByQuizIdOrderByPosition(Long quizId);
    void deleteByQuizId(Long quizId);
}
