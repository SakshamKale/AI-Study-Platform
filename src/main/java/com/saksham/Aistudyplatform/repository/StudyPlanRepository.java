package com.saksham.Aistudyplatform.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import com.saksham.Aistudyplatform.entity.StudyPlan;

public interface StudyPlanRepository extends JpaRepository<StudyPlan, Long> {

    @EntityGraph(attributePaths = "sessions")
    List<StudyPlan> findByUserEmailOrderByCreatedAtDesc(String email);

    @EntityGraph(attributePaths = "sessions")
    Optional<StudyPlan> findByIdAndUserEmail(Long id, String email);
}
