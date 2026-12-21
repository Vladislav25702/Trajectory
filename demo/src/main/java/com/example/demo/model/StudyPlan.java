package com.example.demo.model;

import jakarta.persistence.*;
import java.time.LocalDateTime;
import java.util.List;

@Entity
@Table(name = "study_plans")
public class StudyPlan {
    
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    
    @Column(name = "filename")
    private String filename;
    
    @Column(name = "program_code")
    private String programCode;
    
    @Column(name = "specialization")
    private String specialization;
    
    @Column(name = "start_year")
    private Integer startYear;
    
    @Column(name = "total_credits")
    private Integer totalCredits;
    
    @Column(name = "total_skills")
    private Integer totalSkills;
    
    @Column(name = "total_disciplines")
    private Integer totalDisciplines;
    
    @Column(name = "created_at")
    private LocalDateTime createdAt;
    
    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
    }

    @Column(name = "student_id")
private Long studentId;

public Long getStudentId() { return studentId; }
public void setStudentId(Long studentId) { this.studentId = studentId; }
    
    // Геттеры и сеттеры
    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    
    public String getFilename() { return filename; }
    public void setFilename(String filename) { this.filename = filename; }
    
    public String getProgramCode() { return programCode; }
    public void setProgramCode(String programCode) { this.programCode = programCode; }
    
    public String getSpecialization() { return specialization; }
    public void setSpecialization(String specialization) { this.specialization = specialization; }
    
    public Integer getStartYear() { return startYear; }
    public void setStartYear(Integer startYear) { this.startYear = startYear; }
    
    public Integer getTotalCredits() { return totalCredits; }
    public void setTotalCredits(Integer totalCredits) { this.totalCredits = totalCredits; }
    
    public Integer getTotalSkills() { return totalSkills; }
    public void setTotalSkills(Integer totalSkills) { this.totalSkills = totalSkills; }
    
    public Integer getTotalDisciplines() { return totalDisciplines; }
    public void setTotalDisciplines(Integer totalDisciplines) { this.totalDisciplines = totalDisciplines; }
    
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}