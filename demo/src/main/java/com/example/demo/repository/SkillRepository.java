package com.example.demo.repository;

import com.example.demo.model.Skill;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import java.util.List;

@Repository
public interface SkillRepository extends JpaRepository<Skill, Long> {
    
    List<Skill> findByStudyPlanId(Long studyPlanId);
    
    List<Skill> findBySourceDiscipline(String discipline);
    
    List<Skill> findBySkillCategory(String category);
    
    @Query("SELECT s FROM Skill s WHERE " +
           "LOWER(s.skillName) LIKE LOWER(CONCAT('%', :query, '%')) OR " +
           "LOWER(s.sourceDiscipline) LIKE LOWER(CONCAT('%', :query, '%'))")
    List<Skill> searchSkills(@Param("query") String query);
    
    @Query("SELECT s.skillCategory, COUNT(s) FROM Skill s GROUP BY s.skillCategory")
    List<Object[]> countSkillsByCategory();

    List<Skill> findByStudyPlanIdAndSkillType(Long studyPlanId, String skillType);

    @Query("SELECT s FROM Skill s JOIN StudyPlan p ON s.studyPlanId = p.id WHERE p.studentId = :studentId")
List<Skill> findByStudentId(@Param("studentId") Long studentId);

@Query("SELECT s FROM Skill s " +
       "JOIN StudyPlan p ON s.studyPlanId = p.id " +
       "JOIN Student st ON st.studyPlanId = p.id " +
       "WHERE st.user.id = :userId")
List<Skill> findByUserId(@Param("userId") Long userId);
}