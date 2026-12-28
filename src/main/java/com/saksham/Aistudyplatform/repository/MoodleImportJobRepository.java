package com.saksham.Aistudyplatform.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.saksham.Aistudyplatform.entity.MoodleImportJob;

public interface MoodleImportJobRepository extends JpaRepository<MoodleImportJob, Long> {

    Optional<MoodleImportJob> findByIdAndUserEmail(Long id, String email);

    boolean existsByUserEmailAndStatusIn(String email, List<String> statuses);

    List<MoodleImportJob> findByStatusIn(List<String> statuses);
}
