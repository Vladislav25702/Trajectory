package com.example.demo.service;

import com.example.demo.model.Skill;
import com.example.demo.repository.SkillRepository;
import com.example.demo.repository.DisciplineRepository;
import com.example.demo.repository.StudyPlanRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import jakarta.annotation.PostConstruct;
import java.util.*;

@Service
public class SkillService {
    
    @Autowired
    private SkillRepository skillRepository;
    
    @Autowired
    private DisciplineRepository disciplineRepository;
    
    @Autowired
    private StudyPlanRepository studyPlanRepository;
    
    @Autowired
    private ImportService importService;
    
    @Value("${skills.file.path}")
    private String skillsFilePath;
    
    @PostConstruct
    public void init() {
        if (skillRepository.count() == 0) {
            System.out.println("📥 Импорт навыков из файла...");
            try {
                importService.importSkillsFromFile(skillsFilePath);
            } catch (Exception e) {
                System.out.println("⚠️ Файл skills_clean.txt не найден — пропускаем импорт");
            }
        }
    }
    
    public List<Skill> getAllSkills() {
        return skillRepository.findAll();
    }
    
    public Map<String, List<Skill>> getSkillsGroupedByDiscipline() {
        List<Skill> allSkills = skillRepository.findAll();
        Map<String, List<Skill>> result = new LinkedHashMap<>();
        for (Skill skill : allSkills) {
            String discipline = skill.getSourceDiscipline() != null ? 
                               skill.getSourceDiscipline() : "Без дисциплины";
            result.computeIfAbsent(discipline, k -> new ArrayList<>()).add(skill);
        }
        return result;
    }
    
    public List<Skill> searchSkills(String query) {
        if (query == null || query.trim().isEmpty()) return Collections.emptyList();
        return skillRepository.searchSkills(query.trim());
    }
    
    public Map<String, Long> getCategoryStats() {
        List<Object[]> results = skillRepository.countSkillsByCategory();
        Map<String, Long> stats = new LinkedHashMap<>();
        for (Object[] row : results) {
            stats.put((String) row[0], (Long) row[1]);
        }
        return stats;
    }
    
    public Map<String, Object> getStatistics() {
        Map<String, Object> stats = new HashMap<>();
        stats.put("totalSkills", skillRepository.count());
        stats.put("totalDisciplines", disciplineRepository.count());
        stats.put("totalStudyPlans", studyPlanRepository.count());
        stats.put("skillsByCategory", getCategoryStats());
        return stats;
    }
}