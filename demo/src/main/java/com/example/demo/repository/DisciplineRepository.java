package com.example.demo.repository;

import com.example.demo.model.Discipline;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.List;

@Repository
public interface DisciplineRepository extends JpaRepository<Discipline, Long> {
    List<Discipline> findByStudyPlanId(Long studyPlanId);
    List<Discipline> findByDisciplineNameContaining(String name);
}