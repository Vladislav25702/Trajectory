package com.example.demo.repository;

import com.example.demo.model.VacancySkill;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.List;

@Repository
public interface VacancySkillRepository extends JpaRepository<VacancySkill, Long> {
    List<VacancySkill> findByVacancyId(Long vacancyId);
}