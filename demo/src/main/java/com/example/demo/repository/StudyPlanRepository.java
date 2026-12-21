package com.example.demo.repository;

import com.example.demo.model.StudyPlan;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.List;
import java.util.Optional;

@Repository
public interface StudyPlanRepository extends JpaRepository<StudyPlan, Long> {
    Optional<StudyPlan> findByFilename(String filename);
    List<StudyPlan> findBySpecializationContaining(String specialization);
}