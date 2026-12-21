package com.example.demo.model;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "skills")
public class Skill {
    
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    
    @Column(name = "study_plan_id")
    private Long studyPlanId;
    
    @Column(name = "skill_name", nullable = false, length = 500)
    private String skillName;
    
    @Column(name = "skill_category")
    private String skillCategory;
    
    @Column(name = "source_discipline")
    private String sourceDiscipline;
    
    @Column(name = "confidence_score")
    private Double confidenceScore;
    
    @Column(name = "created_at")
    private LocalDateTime createdAt;

      @Column(name = "student_id")
    private Long studentId; 

    @Column(name = "skill_type")
private String skillType; // "ORIGINAL" или "CLEANED"

public String getSkillType() { return skillType; }
public void setSkillType(String skillType) { this.skillType = skillType; }
    
    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
    }

    public Long getStudentId() { return studentId; }
    public void setStudentId(Long studentId) { this.studentId = studentId; }
    
    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    
    public Long getStudyPlanId() { return studyPlanId; }
    public void setStudyPlanId(Long studyPlanId) { this.studyPlanId = studyPlanId; }
    
    public String getSkillName() { return skillName; }
    public void setSkillName(String skillName) { this.skillName = skillName; }
    
    public String getSkillCategory() { return skillCategory; }
    public void setSkillCategory(String skillCategory) { this.skillCategory = skillCategory; }
    
    public String getSourceDiscipline() { return sourceDiscipline; }
    public void setSourceDiscipline(String sourceDiscipline) { this.sourceDiscipline = sourceDiscipline; }
    
    public Double getConfidenceScore() { return confidenceScore; }
    public void setConfidenceScore(Double confidenceScore) { this.confidenceScore = confidenceScore; }
    
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
